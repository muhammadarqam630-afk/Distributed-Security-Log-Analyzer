package com.dsla.streaming;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.function.Consumer;

/** Reads one bounded batch per poll. A replacement starts from byte zero. */
final class LogFileFollower implements AutoCloseable {
    private final Path path;
    private final Utf8LogFramer framer;
    private final ByteBuffer buffer;
    private FileChannel channel;
    private Object identity;
    private boolean skipInitialContents;

    LogFileFollower(Path path, int readBytes, int maxLineBytes) {
        this(path, readBytes, maxLineBytes, MonitorConfiguration.StartPosition.BEGINNING);
    }

    LogFileFollower(Path path, int readBytes, int maxLineBytes, MonitorConfiguration.StartPosition start) {
        this.path = Objects.requireNonNull(path);
        if (readBytes < 1) {
            throw new IllegalArgumentException("Read buffer size must be positive");
        }
        buffer = ByteBuffer.allocate(readBytes);
        framer = new Utf8LogFramer(maxLineBytes);
        skipInitialContents = start == MonitorConfiguration.StartPosition.END;
    }

    int poll(Consumer<String> onLine, Runnable onRejectedLine) throws IOException {
        BasicFileAttributes current;
        try {
            current = Files.readAttributes(path, BasicFileAttributes.class);
        } catch (NoSuchFileException missing) {
            skipInitialContents = false;
            return read(onLine, onRejectedLine);
        }
        if (!current.isRegularFile()) {
            throw new IOException("Log path must be a regular file");
        }
        Object currentIdentity = current.fileKey() == null ? current.creationTime() : current.fileKey();
        if (channel != null && !identity.equals(currentIdentity)) {
            int remaining = read(onLine, onRejectedLine);
            if (remaining > 0) {
                return remaining;
            }
            close();
        }
        if (channel == null) {
            try {
                channel = FileChannel.open(path, StandardOpenOption.READ);
            } catch (NoSuchFileException rotated) {
                return 0;
            }
            identity = currentIdentity;
            if (skipInitialContents) {
                long end = channel.size();
                if (end > 0) {
                    ByteBuffer suffix = ByteBuffer.allocate(1);
                    if (channel.read(suffix, end - 1) == 1 && suffix.get(0) != '\n') {
                        framer.discardUntilLineEnd();
                    }
                }
                channel.position(end);
                skipInitialContents = false;
            }
        }
        if (channel.size() < channel.position()) {
            channel.position(0);
            framer.reset();
        }
        return read(onLine, onRejectedLine);
    }

    private int read(Consumer<String> onLine, Runnable onRejectedLine) throws IOException {
        if (channel == null) {
            return 0;
        }
        buffer.clear();
        int size = channel.read(buffer);
        if (size > 0) {
            framer.accept(buffer.flip(), onLine, onRejectedLine);
        }
        return Math.max(0, size);
    }

    @Override
    public void close() throws IOException {
        if (channel != null) {
            try {
                channel.close();
            } finally {
                channel = null;
                identity = null;
                framer.reset();
            }
        }
    }
}
