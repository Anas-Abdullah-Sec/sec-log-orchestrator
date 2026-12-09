package orchestrator;

import java.nio.file.Path;
import java.nio.file.Paths;

public final class JobSpec {
    private final String name;
    private final Path logPath;
    private final int timeoutSeconds;
    private final int maxRetries;

    public JobSpec(String name, Path logPath, int timeoutSeconds, int maxRetries) {
        this.name = name;
        this.logPath = logPath;
        this.timeoutSeconds = timeoutSeconds;
        this.maxRetries = maxRetries;
    }

    public String getName() { return name; }
    public Path getLogPath() { return logPath; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public int getMaxRetries() { return maxRetries; }

    public static JobSpec fromFields(String[] fields) {
        if (fields.length != 4) {
            throw new IllegalArgumentException("Expected 4 pipe-separated fields");
        }
        String name = fields[0].trim();
        String path = fields[1].trim();
        if (name.isEmpty() || path.isEmpty()) {
            throw new IllegalArgumentException("Job name and log path must not be empty");
        }
        int timeout = parsePositive(fields[2].trim(), "timeoutSeconds");
        int retries = parseNonNegative(fields[3].trim(), "maxRetries");
        return new JobSpec(name, Paths.get(path), timeout, retries);
    }

    private static int parsePositive(String value, String field) {
        int parsed = Integer.parseInt(value);
        if (parsed <= 0) throw new IllegalArgumentException(field + " must be > 0");
        return parsed;
    }

    private static int parseNonNegative(String value, String field) {
        int parsed = Integer.parseInt(value);
        if (parsed < 0) throw new IllegalArgumentException(field + " must be >= 0");
        return parsed;
    }
}
