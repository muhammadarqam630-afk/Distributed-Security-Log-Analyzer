package com.dsla.app;

import com.dsla.streaming.LogMonitor;
import com.dsla.streaming.MonitorConfiguration;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class MonitoringCli {
    static final String USAGE = "monitor PATH [--threshold N] [--window-seconds N] "
            + "[--queue N] [--retained N] [--poll-ms N] [--run-seconds N]";

    record Options(MonitorConfiguration config, int runSeconds) {}

    static Options parse(String[] args) {
        if (args.length < 2 || args.length % 2 != 0 || args[1].startsWith("--")) {
            throw new IllegalArgumentException(USAGE);
        }
        var path = Path.of(args[1]);
        var defaults = MonitorConfiguration.defaults(path);
        Map<String, Integer> values = new HashMap<>();
        for (int i = 2; i < args.length; i += 2) {
            String name = args[i];
            switch (name) {
                case "--threshold", "--window-seconds", "--queue", "--retained", "--poll-ms", "--run-seconds" -> {
                    if (values.putIfAbsent(name, Integer.parseInt(args[i + 1])) != null) {
                        throw new IllegalArgumentException("Duplicate option " + name);
                    }
                }
                default -> throw new IllegalArgumentException("Unknown option " + name);
            }
        }
        int runSeconds = values.getOrDefault("--run-seconds", 0);
        if (values.containsKey("--run-seconds") && runSeconds < 1) {
            throw new IllegalArgumentException("Run duration must be positive");
        }
        var config = new MonitorConfiguration(path,
                values.getOrDefault("--threshold", defaults.threshold()),
                Duration.ofSeconds(values.getOrDefault("--window-seconds", (int) defaults.window().toSeconds())),
                values.getOrDefault("--retained", defaults.retainedEvents()),
                values.getOrDefault("--queue", defaults.queueCapacity()),
                Duration.ofMillis(values.getOrDefault("--poll-ms", (int) defaults.pollInterval().toMillis())));
        return new Options(config, runSeconds);
    }

    static void execute(String[] args, PrintStream output) throws InterruptedException, ExecutionException {
        if (args.length == 2 && "--help".equals(args[1])) {
            output.println(USAGE);
            return;
        }
        Options options = parse(args);
        var monitor = LogMonitor.start(options.config(), output::println);
        var shutdown = new Thread(() -> {
            monitor.requestStop();
            monitor.completion().handle((ignored, failure) -> null).toCompletableFuture().join();
            output.println(monitor.snapshot());
        }, "dsla-monitor-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdown);
        try {
            var completion = monitor.completion().toCompletableFuture();
            if (options.runSeconds() == 0) {
                completion.get();
            } else {
                try {
                    completion.get(options.runSeconds(), TimeUnit.SECONDS);
                } catch (TimeoutException elapsed) {
                    monitor.requestStop();
                    completion.get();
                }
            }
            output.println(monitor.snapshot());
        } finally {
            monitor.requestStop();
            try {
                Runtime.getRuntime().removeShutdownHook(shutdown);
            } catch (IllegalStateException shutdownInProgress) {
                // The hook owns draining after Ctrl+C.
            }
        }
    }
}
