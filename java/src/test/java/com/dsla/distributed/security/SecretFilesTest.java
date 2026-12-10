package com.dsla.distributed.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SecretFilesTest {
    @TempDir Path directory;

    @Test
    void preservesSpacesAndRemovesOneWindowsLineEnding() throws Exception {
        Path file = directory.resolve("password");
        Files.writeString(file, " secret \r\n");
        assertArrayEquals(" secret ".toCharArray(), SecretFiles.password(file));
    }

    @Test
    void rejectsOversizedAndMultilineSecrets() throws Exception {
        Path file = directory.resolve("password");
        for (String invalid : new String[]{"", "one\ntwo", "a".repeat(4097), "abc\0def"}) {
            Files.writeString(file, invalid);
            assertThrows(IOException.class, () -> SecretFiles.password(file));
        }
    }
}
