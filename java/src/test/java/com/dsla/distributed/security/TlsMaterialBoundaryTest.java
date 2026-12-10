package com.dsla.distributed.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import static org.junit.jupiter.api.Assertions.*;

class TlsMaterialBoundaryTest {
    @TempDir Path directory;

    @Test
    void acceptsExactlyTheMaximumUtf8LengthAndRejectsTheNextByte() throws Exception {
        Path file = directory.resolve("password");
        String maximum = "é".repeat(2048);
        Files.writeString(file, maximum);
        TlsFixtures.protect(file);
        assertArrayEquals(maximum.toCharArray(), SecretFiles.password(file));
        Files.writeString(file, maximum + "!");
        assertThrows(IOException.class, () -> SecretFiles.password(file));
        Files.write(file, new byte[]{(byte) 0xc3});
        assertThrows(IOException.class, () -> SecretFiles.password(file));
    }

    @Test
    void rejectsGroupReadablePrivateMaterialOnPosix() throws Exception {
        Path file = directory.resolve("private-file");
        Files.writeString(file, "temporary fixture");
        if (Files.getFileStore(file).supportsFileAttributeView("posix")) {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r-----"));
            assertThrows(IOException.class, () -> SecretFiles.requirePrivate(file));
        } else {
            assertDoesNotThrow(() -> SecretFiles.requirePrivate(file));
        }
    }
}
