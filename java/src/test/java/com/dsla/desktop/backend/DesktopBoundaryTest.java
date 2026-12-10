package com.dsla.desktop.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DesktopBoundaryTest {
    @TempDir Path folder;

    @Test void acceptsSupportedMaximumRuntimeSettings() throws IOException {
        var input = Files.createFile(folder.resolve("input.csv"));
        var request = new RunRequest(Engine.SEQUENTIAL, input, 16, 16, 4, 1_000_000,
                4096, 65536, 1800, null, null, 1024, "python");
        assertEquals(4096, request.chunk());
        assertEquals(65536, request.queue());
        assertEquals(1800, request.timeoutSeconds());
    }
}
