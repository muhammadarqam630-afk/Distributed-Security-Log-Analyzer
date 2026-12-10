package com.dsla.distributed.security;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** Loads a single UTF-8 password line while preserving significant spaces. */
final class SecretFiles {
    private static final int MAX_BYTES = 4096;

    private SecretFiles() {}

    static char[] password(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            throw new IOException("TLS password file must be a regular file");
        }
        byte[] bytes;
        try (var input = Files.newInputStream(file)) {
            bytes = input.readNBytes(MAX_BYTES + 1);
        }
        if (bytes.length > MAX_BYTES) {
            Arrays.fill(bytes, (byte) 0);
            throw new IOException("TLS password file exceeds the size limit");
        }
        CharBuffer decoded = null;
        try {
            decoded = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
            int end = decoded.limit();
            if (end > 0 && decoded.get(end - 1) == '\n') {
                end--;
                if (end > 0 && decoded.get(end - 1) == '\r') {
                    end--;
                }
            }
            if (end == 0) {
                throw new IOException("TLS password file is empty");
            }
            for (int i = 0; i < end; i++) {
                char value = decoded.get(i);
                if (value == '\r' || value == '\n' || value == '\0') {
                    throw new IOException("TLS password file must contain one password line");
                }
            }
            char[] password = new char[end];
            decoded.get(password);
            return password;
        } catch (CharacterCodingException invalid) {
            throw new IOException("TLS password file is not valid UTF-8", invalid);
        } finally {
            Arrays.fill(bytes, (byte) 0);
            if (decoded != null && decoded.hasArray()) {
                Arrays.fill(decoded.array(), '\0');
            }
        }
    }
}
