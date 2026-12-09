package orchestrator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

public final class ReportBuilder {
    public void write(Path reportPath, List<JobOutcome> outcomes) throws IOException {
        Path parent = reportPath.getParent();
        if (parent != null) Files.createDirectories(parent);

        StringBuilder report = new StringBuilder();
        report.append("SECURITY LOG TRIAGE REPORT\n");
        report.append("Generated: ").append(Instant.now()).append('\n');
        report.append("========================================\n\n");

        for (JobOutcome outcome : outcomes) {
            report.append("Job: ").append(outcome.getJobName()).append('\n');
            report.append("Status: ").append(outcome.isSuccessful() ? "SUCCESS" : "FAILED").append('\n');
            report.append("Attempts: ").append(outcome.getAttempts()).append('\n');
            if (outcome.isSuccessful()) {
                report.append("Worker JSON:\n").append(outcome.getWorkerJson()).append('\n');
            } else {
                report.append("Error: ").append(outcome.getError()).append('\n');
            }
            report.append("----------------------------------------\n");
        }

        long succeeded = outcomes.stream().filter(JobOutcome::isSuccessful).count();
        report.append("\nTotals: ").append(succeeded).append(" succeeded, ")
                .append(outcomes.size() - succeeded).append(" failed\n");
        Files.write(reportPath, report.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static final class JobOutcome {
        private final String jobName;
        private final boolean successful;
        private final int attempts;
        private final String workerJson;
        private final String error;

        public JobOutcome(String jobName, boolean successful, int attempts, String workerJson, String error) {
            this.jobName = jobName;
            this.successful = successful;
            this.attempts = attempts;
            this.workerJson = workerJson;
            this.error = error;
        }

        public String getJobName() { return jobName; }
        public boolean isSuccessful() { return successful; }
        public int getAttempts() { return attempts; }
        public String getWorkerJson() { return workerJson; }
        public String getError() { return error; }
    }
}
