package orchestrator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class JobLoader {
    public List<JobSpec> load(Path configPath) throws IOException {
        List<JobSpec> jobs = new ArrayList<>();
        Set<String> names = new HashSet<>();
        List<String> lines = Files.readAllLines(configPath);

        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            try {
                JobSpec job = JobSpec.fromFields(line.split("\\|", -1));
                if (!names.add(job.getName())) {
                    throw new IllegalArgumentException("Duplicate job name: " + job.getName());
                }
                jobs.add(job);
            } catch (RuntimeException ex) {
                throw new IOException("Invalid config at line " + (i + 1) + ": " + ex.getMessage(), ex);
            }
        }
        if (jobs.isEmpty()) throw new IOException("No jobs found in " + configPath);
        return jobs;
    }
}
