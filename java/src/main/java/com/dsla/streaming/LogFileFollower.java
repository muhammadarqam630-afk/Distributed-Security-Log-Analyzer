package com.dsla.streaming;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Objects;
import java.util.function.Consumer;

/** Reads one bounded batch per poll. A replacement starts from byte zero. */
final class LogFileFollower implements AutoCloseable {
    private final Path path;
    private final Utf8LogFramer framer;
    private final ByteBuffer buffer;
    private final byte[] anchor = new byte[64];
    private final ByteBuffer anchorCheck = ByteBuffer.allocate(anchor.length);
    private int anchorSize;
    private FileChannel channel;
    private Object identity;
    private boolean skipInitialContents;
    private boolean sourcePresent;

    boolean sourcePresent() { return sourcePresent; }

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
            sourcePresent = false;
            skipInitialContents = false;
            return read(onLine, onRejectedLine);
        }
        if (!current.isRegularFile()) {
            throw new IOException("Log path must be a regular file");
        }
        sourcePresent = true;
        Object currentIdentity = identityOf(current);
        if (channel != null) {
            long offset = channel.position();
            boolean sameOpenContent = hasSameAnchor(channel, offset);
            boolean changed = !identity.equals(currentIdentity)
                    || (current.fileKey() == null && !pathHasSameAnchor(offset));
            if (changed) {
                if (sameOpenContent) {
                    int remaining = read(onLine, onRejectedLine);
                    if (remaining > 0) {
                        return remaining;
                    }
                }
                close();
            } else if (channel.size() < offset || !sameOpenContent) {
                channel.position(0);
                framer.reset();
                anchorSize = 0;
            }
        }
        if (channel == null) {
            if (!openIfUnchanged(currentIdentity)) {
                return 0;
            }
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
        return read(onLine, onRejectedLine);
    }

    private boolean openIfUnchanged(Object expected) throws IOException {
        try {
            channel = FileChannel.open(path, StandardOpenOption.READ);
            var opened = Files.readAttributes(path, BasicFileAttributes.class);
            if (opened.isRegularFile() && expected.equals(identityOf(opened))) {
                identity = expected;
                return true;
            }
        } catch (NoSuchFileException rotated) {
            // The writer can move or delete the path between either lookup and open.
        } catch (IOException failure) {
            try {
                close();
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);
            }
            throw failure;
        }
        close();
        return false;
    }

    private static Object identityOf(BasicFileAttributes attributes) {
        return attributes.fileKey() == null ? attributes.creationTime() : attributes.fileKey();
    }

    private int read(Consumer<String> onLine, Runnable onRejectedLine) throws IOException {
        if (channel == null) {
            return 0;
        }
        buffer.clear();
        int size = channel.read(buffer);
        if (size > 0) {
            int newBytes = Math.min(size, anchor.length);
            int retained = Math.min(anchorSize, anchor.length - newBytes);
            System.arraycopy(anchor, anchorSize - retained, anchor, 0, retained);
            buffer.flip();
            buffer.get(size - newBytes, anchor, retained, newBytes);
            anchorSize = retained + newBytes;
            framer.accept(buffer, onLine, onRejectedLine);
        }
        return Math.max(0, size);
    }

    private boolean pathHasSameAnchor(long offset) throws IOException {
        if (anchorSize == 0) {
            return true;
        }
        try (var current = FileChannel.open(path, StandardOpenOption.READ)) {
            return hasSameAnchor(current, offset);
        } catch (NoSuchFileException rotated) {
            return false;
        }
    }

    private boolean hasSameAnchor(FileChannel source, long offset) throws IOException {
        if (anchorSize == 0) {
            return true;
        }
        long start = offset - anchorSize;
        anchorCheck.clear().limit(anchorSize);
        while (anchorCheck.hasRemaining()) {
            if (source.read(anchorCheck, start + anchorCheck.position()) <= 0) {
                return false;
            }
        }
        return Arrays.equals(anchor, 0, anchorSize, anchorCheck.array(), 0, anchorSize);
    }

    @Override
    public void close() throws IOException {
        if (channel != null) {
            try {
                channel.close();
            } finally {
                channel = null;
                identity = null;
                anchorSize = 0;
                framer.reset();
            }
        }
    }
}
