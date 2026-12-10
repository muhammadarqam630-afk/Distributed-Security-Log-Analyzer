package com.dsla.streaming;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.Consumer;

/** Frames newline-delimited UTF-8 records across arbitrary read boundaries. */
final class Utf8LogFramer {
    private final byte[] pending;
    private int length;
    private boolean oversized;
    private boolean discardPrefix;

    Utf8LogFramer(int maxLineBytes) {
        if (maxLineBytes < 1) {
            throw new IllegalArgumentException("Maximum line size must be positive");
        }
        pending = new byte[maxLineBytes];
    }

    void accept(ByteBuffer input, Consumer<String> onLine, Runnable onRejectedLine) {
        Objects.requireNonNull(input);
        Objects.requireNonNull(onLine);
        Objects.requireNonNull(onRejectedLine);
        while (input.hasRemaining()) {
            byte next = input.get();
            if (discardPrefix) {
                discardPrefix = next != '\n';
            } else if (next == '\n') {
                emit(onLine, onRejectedLine);
            } else if (!oversized) {
                if (length == pending.length) {
                    oversized = true;
                } else {
                    pending[length++] = next;
                }
            }
        }
    }

    void reset() {
        length = 0;
        oversized = false;
        discardPrefix = false;
    }

    void discardUntilLineEnd() {
        reset();
        discardPrefix = true;
    }

    private void emit(Consumer<String> onLine, Runnable onRejectedLine) {
        int contentLength = length;
        if (contentLength > 0 && pending[contentLength - 1] == '\r') {
            contentLength--;
        }
        boolean reject = oversized;
        reset();
        if (reject) {
            onRejectedLine.run();
            return;
        }
        String line;
        try {
            line = StandardCharsets.UTF_8.newDecoder()
                    .decode(ByteBuffer.wrap(pending, 0, contentLength)).toString();
        } catch (CharacterCodingException malformed) {
            onRejectedLine.run();
            return;
        }
        onLine.accept(line);
    }
}
