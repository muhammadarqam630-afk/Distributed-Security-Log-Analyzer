package com.dsla.cuda;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

/** Native CUDA executable and bounded launch/process settings. */
public record CudaConfiguration(Path executable, int blockSize, int gridSize,
                                int failureThreshold, Duration timeout) {
    public CudaConfiguration {
        executable = Objects.requireNonNull(executable).toAbsolutePath().normalize();
        Objects.requireNonNull(timeout);
        if (blockSize < 32 || blockSize > 1024 || (blockSize & (blockSize - 1)) != 0
                || gridSize < 0 || gridSize > 65535 || failureThreshold < 1
                || timeout.compareTo(Duration.ofMillis(1)) < 0 || timeout.compareTo(Duration.ofMinutes(30)) > 0) {
            throw new IllegalArgumentException("Invalid CUDA configuration");
        }
    }
    public static CudaConfiguration defaults(Path executable) {
        return new CudaConfiguration(executable, 256, 0, 5, Duration.ofMinutes(2));
    }
}
