package com.dsla.desktop.backend;

import com.dsla.distributed.coordinator.WorkerHealthRegistry;
import com.dsla.distributed.scheduler.DistributedScheduler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Optional;
import java.util.Properties;

/** Transfers the latest bounded snapshot between the child and desktop JVMs. */
final class WorkerSnapshotFile {
    static final String NAME = "worker-monitor.properties";

    private WorkerSnapshotFile() {}

    static void write(Path directory, WorkerSnapshot snapshot) throws IOException {
        Properties data = new Properties();
        data.setProperty("time", snapshot.observedAt().toString());
        data.setProperty("finished", Boolean.toString(snapshot.finished()));
        data.setProperty("workers", Integer.toString(snapshot.workers().size()));
        for (int index = 0; index < snapshot.workers().size(); index++) {
            var worker = snapshot.workers().get(index);
            String key = "worker." + index + ".";
            data.setProperty(key + "id", worker.id());
            data.setProperty(key + "endpoint", worker.endpoint());
            data.setProperty(key + "state", worker.state().name());
            data.setProperty(key + "heartbeat", worker.heartbeat().map(Instant::toString).orElse(""));
            data.setProperty(key + "active", Integer.toString(worker.activeTasks()));
        }
        var progress = snapshot.progress();
        var counters = new long[]{progress.total(), progress.completed(), progress.restored(),
                progress.failures(), progress.retries(), progress.reassignments(),
                snapshot.successfulProbes(), snapshot.failedProbes()};
        for (int index = 0; index < counters.length; index++) {
            data.setProperty("count." + index, Long.toString(counters[index]));
        }
        Path temporary = Files.createTempFile(directory, "worker-snapshot-", ".tmp");
        try {
            try (var output = Files.newBufferedWriter(temporary)) {
                data.store(output, "DSLA worker snapshot");
            }
            Files.move(temporary, directory.resolve(NAME), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static WorkerSnapshot read(Path path) throws IOException {
        if (Files.size(path) > 32_768) throw new IOException("Worker snapshot is too large");
        var data = new Properties();
        try (var input = Files.newBufferedReader(path)) {
            data.load(input);
            int count = Integer.parseInt(data.getProperty("workers"));
            if (count < 0 || count > 64) throw new IllegalArgumentException("Invalid worker count");
            var workers = new ArrayList<WorkerSnapshot.Worker>(count);
            for (int index = 0; index < count; index++) {
                String key = "worker." + index + ".";
                String heartbeat = data.getProperty(key + "heartbeat", "");
                workers.add(new WorkerSnapshot.Worker(data.getProperty(key + "id"), data.getProperty(key + "endpoint"),
                        WorkerHealthRegistry.State.valueOf(data.getProperty(key + "state")),
                        heartbeat.isEmpty() ? Optional.empty() : Optional.of(Instant.parse(heartbeat)),
                        Integer.parseInt(data.getProperty(key + "active"))));
            }
            var numbers = new long[8];
            for (int index = 0; index < numbers.length; index++) {
                numbers[index] = Long.parseLong(data.getProperty("count." + index));
            }
            var progress = new DistributedScheduler.Progress(Math.toIntExact(numbers[0]), Math.toIntExact(numbers[1]),
                    Math.toIntExact(numbers[2]), numbers[3], numbers[4], numbers[5]);
            return new WorkerSnapshot(Instant.parse(data.getProperty("time")), workers, progress,
                    numbers[6], numbers[7], Boolean.parseBoolean(data.getProperty("finished")));
        } catch (RuntimeException invalid) {
            throw new IOException("Invalid worker snapshot", invalid);
        }
    }
}
