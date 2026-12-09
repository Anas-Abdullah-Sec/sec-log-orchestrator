
package orchestrator;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class WorkerRunner {
    private final Path pythonExecutable;
    private final Path workerScript;

    public WorkerRunner(Path pythonExecutable, Path workerScript) {
        this.pythonExecutable = pythonExecutable;
        this.workerScript = workerScript;
    }

    public AttemptHandle newHandle(String key) {
        return new AttemptHandle(key);
    }

    public AttemptResult runAttempt(JobSpec job, AttemptHandle handle)
            throws Exception {

        ProcessBuilder builder = new ProcessBuilder(
                pythonExecutable.toString(),
                workerScript.toString(),
                job.getLogPath().toString()
        );

        Process process = builder.start();
        handle.attach(process);

        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();

        Thread outReader = streamReader(
                process.getInputStream(), stdout, "stdout-" + handle.key
        );
        Thread errReader = streamReader(
                process.getErrorStream(), stderr, "stderr-" + handle.key
        );

        try {
            int exitCode = process.waitFor();

            outReader.join();
            errReader.join();

            String output = stdout.toString(
                    StandardCharsets.UTF_8.name()
            ).trim();

            String error = stderr.toString(
                    StandardCharsets.UTF_8.name()
            ).trim();

            if (exitCode != 0) {
                throw new IOException(
                        "Worker exited with code " + exitCode
                        + (error.isEmpty() ? "" : ": " + error)
                );
            }

            if (output.isEmpty()) {
                throw new IOException("Worker returned empty stdout");
            }

            return new AttemptResult(output);

        } catch (InterruptedException ex) {
            process.destroyForcibly();

            try {
                process.waitFor();
                outReader.join();
                errReader.join();
            } catch (InterruptedException cleanupEx) {
                ex.addSuppressed(cleanupEx);
            }

            Thread.currentThread().interrupt();
            throw ex;

        } finally {
            if (process.isAlive()) {
                process.destroyForcibly();
            }

            handle.detach(process);
        }
    }

    private Thread streamReader(
            InputStream input,
            ByteArrayOutputStream target,
            String name) {

        Thread thread = new Thread(() -> {
            try (InputStream stream = input) {
                byte[] buffer = new byte[4096];
                int read;

                while ((read = stream.read(buffer)) != -1) {
                    target.write(buffer, 0, read);
                }

            } catch (IOException ignored) {
                // Stream may close during process termination.
            }
        }, name);

        thread.setDaemon(true);
        thread.start();

        return thread;
    }

    public static final class AttemptHandle {
        private final String key;

        private final AtomicReference<Process> process =
                new AtomicReference<>();

        private final AtomicBoolean cancelled =
                new AtomicBoolean(false);

        private AttemptHandle(String key) {
            this.key = key;
        }

        private void attach(Process running) {
            process.set(running);

            if (cancelled.get()) {
                running.destroyForcibly();
            }
        }

        private void detach(Process finished) {
            process.compareAndSet(finished, null);
        }

        public void terminate() {
            cancelled.set(true);

            Process running = process.get();

            if (running != null && running.isAlive()) {
                running.destroyForcibly();

                try {
                    running.waitFor();
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
        }
    }

    public static final class AttemptResult {
        private final String json;

        public AttemptResult(String json) {
            this.json = json;
        }

        public String getJson() {
            return json;
        }
    }
}
