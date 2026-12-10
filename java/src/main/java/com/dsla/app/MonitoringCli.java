package com.dsla.app;

import com.dsla.detection.DetectionWindows;
import com.dsla.detection.LoginHours;
import com.dsla.streaming.LogMonitor;
import com.dsla.streaming.MonitorConfiguration;

import java.io.PrintStream;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class MonitoringCli {
    static final String USAGE = "monitor PATH [--threshold N] [--window-seconds N] "
            + "[--queue N] [--retained N] [--poll-ms N] [--run-seconds N] [--start beginning|end] "
            + "[--recovery-seconds N] [--spray-seconds N] [--distributed-seconds N] [--login-hours HH:mm-HH:mm]";

    record Options(MonitorConfiguration config, int runSeconds) {}

    static Options parse(String[] args) {
        if (args.length < 2 || args.length % 2 != 0 || args[1].startsWith("--")) {
            throw new IllegalArgumentException(USAGE);
        }
        var path = Path.of(args[1]);
        var defaults = MonitorConfiguration.defaults(path);
        Map<String, Integer> values = new HashMap<>();
        MonitorConfiguration.StartPosition start = null;
        LoginHours loginHours = null;
        for (int i = 2; i < args.length; i += 2) {
            String name = args[i];
            switch (name) {
                case "--threshold", "--window-seconds", "--queue", "--retained", "--poll-ms",
                        "--run-seconds", "--recovery-seconds", "--spray-seconds", "--distributed-seconds" -> {
                    if (values.putIfAbsent(name, Integer.parseInt(args[i + 1])) != null) {
                        throw new IllegalArgumentException("Duplicate option " + name);
                    }
                }
                case "--start" -> {
                    if (start != null) {
                        throw new IllegalArgumentException("Duplicate option " + name);
                    }
                    start = MonitorConfiguration.StartPosition.valueOf(args[i + 1].toUpperCase(Locale.ROOT));
                }
                case "--login-hours" -> {
                    if (loginHours != null) {
                        throw new IllegalArgumentException("Duplicate option " + name);
                    }
                    String[] hours = args[i + 1].split("-", -1);
                    if (hours.length != 2) {
                        throw new IllegalArgumentException("Login hours must use HH:mm-HH:mm");
                    }
                    try {
                        loginHours = new LoginHours(LocalTime.parse(hours[0]), LocalTime.parse(hours[1]));
                    } catch (DateTimeParseException invalidTime) {
                        throw new IllegalArgumentException("Login hours must use HH:mm-HH:mm", invalidTime);
                    }
                }
                default -> throw new IllegalArgumentException("Unknown option " + name);
            }
        }
        int runSeconds = values.getOrDefault("--run-seconds", 0);
        if (values.containsKey("--run-seconds") && runSeconds < 1) {
            throw new IllegalArgumentException("Run duration must be positive");
        }
        int window = values.getOrDefault("--window-seconds", (int) defaults.window().toSeconds());
        var windows = new DetectionWindows(
                Duration.ofSeconds(values.getOrDefault("--recovery-seconds", window)),
                Duration.ofSeconds(values.getOrDefault("--spray-seconds", window)),
                Duration.ofSeconds(values.getOrDefault("--distributed-seconds", window)));
        var config = new MonitorConfiguration(path,
                values.getOrDefault("--threshold", defaults.threshold()),
                Duration.ofSeconds(window),
                values.getOrDefault("--retained", defaults.retainedEvents()),
                values.getOrDefault("--queue", defaults.queueCapacity()),
                Duration.ofMillis(values.getOrDefault("--poll-ms", (int) defaults.pollInterval().toMillis())),
                windows, start == null ? defaults.startPosition() : start, loginHours);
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
