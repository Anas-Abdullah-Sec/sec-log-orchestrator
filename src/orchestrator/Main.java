
package orchestrator;

import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class Main {
    private static final String PYTHON =
            System.getProperty("python.executable", "python");

    private Main() { }

    public static void main(String[] args) {
        try {
            run();
        } catch (Exception ex) {
            System.err.println(
                    "Orchestrator startup failed: " + ex.getMessage()
            );
            System.exit(1);
        }
    }

    private static void run() throws Exception {
        JobLoader loader = new JobLoader();
        List<JobSpec> jobs = loader.load(
                Paths.get("config", "jobs.conf")
        );

        WorkerRunner runner = new WorkerRunner(
                Paths.get(PYTHON),
                Paths.get("workers", "triage_worker.py")
        );

        int poolSize = Math.max(
                1,
                Math.min(jobs.size(),
                        Runtime.getRuntime().availableProcessors())
        );

        ExecutorService executor =
                Executors.newFixedThreadPool(poolSize);

        List<ReportBuilder.JobOutcome> outcomes =
                new ArrayList<>();

        try {
            List<PendingJob> pending = new ArrayList<>();

            for (JobSpec job : jobs) {
                pending.add(new PendingJob(
                        job, submit(executor, runner, job, 1)
                ));
            }

            for (PendingJob item : pending) {
                outcomes.add(resolveJob(executor, runner, item));
            }

        } finally {
            executor.shutdownNow();
            executor.awaitTermination(5, TimeUnit.SECONDS);
        }

        new ReportBuilder().write(
                Paths.get("reports", "triage-report.txt"),
                outcomes
        );

        long failed = outcomes.stream()
                .filter(o -> !o.isSuccessful())
                .count();

        System.out.println(
                "Completed " + outcomes.size()
                        + " job(s); failures: " + failed
        );

        System.out.println(
                "Report: reports/triage-report.txt"
        );
    }

    private static PendingAttempt submit(
            ExecutorService executor,
            WorkerRunner runner,
            JobSpec job,
            int attempt) {

        String key = job.getName() + "-" + attempt;
        WorkerRunner.AttemptHandle handle =
                runner.newHandle(key);

        Callable<WorkerRunner.AttemptResult> task =
                () -> runner.runAttempt(job, handle);

        return new PendingAttempt(
                executor.submit(task),
                handle,
                System.nanoTime()
        );
    }

    private static ReportBuilder.JobOutcome resolveJob(
            ExecutorService executor,
            WorkerRunner runner,
            PendingJob pending) {

        JobSpec job = pending.job;
        PendingAttempt attempt = pending.firstAttempt;

        int attemptsUsed = 0;
        String lastError = "Unknown worker failure";

        while (attemptsUsed <= job.getMaxRetries()) {
            attemptsUsed++;

            try {
                long timeoutNanos = TimeUnit.SECONDS.toNanos(
                        job.getTimeoutSeconds()
                );

                long elapsedNanos =
                        System.nanoTime() - attempt.submittedAtNanos;

                long remainingNanos = timeoutNanos - elapsedNanos;

                if (remainingNanos <= 0) {
                    throw new TimeoutException();
                }

                WorkerRunner.AttemptResult result =
                        attempt.future.get(
                                remainingNanos,
                                TimeUnit.NANOSECONDS
                        );

                return new ReportBuilder.JobOutcome(
                        job.getName(),
                        true,
                        attemptsUsed,
                        result.getJson(),
                        null
                );

            } catch (TimeoutException ex) {
                lastError = "Timed out after "
                        + job.getTimeoutSeconds() + " second(s)";

                attempt.handle.terminate();
                attempt.future.cancel(true);

            } catch (ExecutionException ex) {
                Throwable cause = ex.getCause();

                lastError = cause == null
                        ? ex.toString()
                        : cause.getMessage();

                if (lastError == null || lastError.isBlank()) {
                    lastError = "Worker execution failed";
                }

            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();

                attempt.handle.terminate();
                attempt.future.cancel(true);

                return new ReportBuilder.JobOutcome(
                        job.getName(),
                        false,
                        attemptsUsed,
                        null,
                        "Orchestrator interrupted"
                );
            }

            if (attemptsUsed <= job.getMaxRetries()) {
                long delayMs = Math.min(
                        4000L,
                        500L * (1L << Math.min(attemptsUsed - 1, 3))
                );

                try {
                    TimeUnit.MILLISECONDS.sleep(delayMs);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();

                    return new ReportBuilder.JobOutcome(
                            job.getName(),
                            false,
                            attemptsUsed,
                            null,
                            "Orchestrator interrupted during retry backoff"
                    );
                }

                attempt = submit(
                        executor,
                        runner,
                        job,
                        attemptsUsed + 1
                );
            }
        }

        return new ReportBuilder.JobOutcome(
                job.getName(),
                false,
                attemptsUsed,
                null,
                lastError
        );
    }

    private static final class PendingJob {
        private final JobSpec job;
        private final PendingAttempt firstAttempt;

        private PendingJob(
                JobSpec job,
                PendingAttempt firstAttempt) {
            this.job = job;
            this.firstAttempt = firstAttempt;
        }
    }

    private static final class PendingAttempt {
        private final Future<WorkerRunner.AttemptResult> future;
        private final WorkerRunner.AttemptHandle handle;
        private final long submittedAtNanos;

        private PendingAttempt(
                Future<WorkerRunner.AttemptResult> future,
                WorkerRunner.AttemptHandle handle,
                long submittedAtNanos) {
            this.future = future;
            this.handle = handle;
            this.submittedAtNanos = submittedAtNanos;
        }
    }
}
