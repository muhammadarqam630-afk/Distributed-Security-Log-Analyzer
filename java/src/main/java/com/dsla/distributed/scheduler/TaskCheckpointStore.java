package com.dsla.distributed.scheduler;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.TaskResponse;
import com.dsla.distributed.protocol.MessageCodec;
import com.dsla.distributed.protocol.ProtocolConstants;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Stores verified responses using an atomic, checksummed file per task. */
public final class TaskCheckpointStore {
    private static final int MAGIC = 0x44534331;
    private static final int DIGEST_LENGTH = 32;
    private static final int MAX_RESPONSE = ProtocolConstants.HEADER_BYTES + ProtocolConstants.MAX_PAYLOAD_BYTES;
    private final Path directory;

    public TaskCheckpointStore(Path directory) throws IOException {
        this.directory = Files.createDirectories(Objects.requireNonNull(directory, "Checkpoint directory"));
    }

    @FunctionalInterface
    public interface RunLock extends AutoCloseable {
        @Override
        void close() throws IOException;
    }

    /** Keeps two coordinator runs from writing the same checkpoint directory. */
    public RunLock lockRun() throws IOException {
        var channel = FileChannel.open(directory.resolve(".dsla.lock"), StandardOpenOption.CREATE,
                StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
        try {
            if (channel.tryLock() == null) {
                throw new IOException("Checkpoint directory is already in use");
            }
            return channel::close;
        } catch (OverlappingFileLockException inUse) {
            var failure = new IOException("Checkpoint directory is already in use", inUse);
            closeAfterFailure(channel, failure);
            throw failure;
        } catch (IOException failure) {
            closeAfterFailure(channel, failure);
            throw failure;
        }
    }

    private static void closeAfterFailure(FileChannel channel, IOException failure) {
        try {
            channel.close();
        } catch (IOException cleanupFailure) {
            failure.addSuppressed(cleanupFailure);
        }
    }

    /** Binds this directory to one complete, ordered task plan while a run lock is held. */
    public void bindPlan(List<DistributedTask> tasks) throws IOException {
        var digest = sha256();
        for (var task : tasks) {
            digest.update(taskFingerprint(task));
        }
        byte[] fingerprint = digest.digest();
        Path manifest = directory.resolve(".dsla.plan");
        if (Files.notExists(manifest, LinkOption.NOFOLLOW_LINKS)) {
            writeAtomically(manifest, data -> data.write(fingerprint));
            return;
        }
        try (var input = Files.newInputStream(manifest, LinkOption.NOFOLLOW_LINKS)) {
            if (!MessageDigest.isEqual(fingerprint, input.readNBytes(DIGEST_LENGTH + 1))) {
                throw new IOException("Checkpoint directory belongs to a different task plan");
            }
        }
    }

    public Optional<TaskResponse> load(DistributedTask task) throws IOException {
        Path path = pathFor(task);
        if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
            return Optional.empty();
        }
        try (var data = new DataInputStream(Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS))) {
            if (data.readInt() != MAGIC
                    || !MessageDigest.isEqual(taskFingerprint(task), data.readNBytes(DIGEST_LENGTH))) {
                throw new IOException("Checkpoint does not match task input: " + task.taskId());
            }
            byte[] expected = data.readNBytes(DIGEST_LENGTH);
            byte[] wire = data.readNBytes(MAX_RESPONSE + 1);
            if (wire.length > MAX_RESPONSE || !MessageDigest.isEqual(expected, sha256().digest(wire))) {
                throw new IOException("Corrupt checkpoint response: " + task.taskId());
            }
            var input = new ByteArrayInputStream(wire);
            var response = MessageCodec.readResponse(input);
            if (input.available() != 0) {
                throw new IOException("Trailing checkpoint response data: " + task.taskId());
            }
            validate(task, response);
            return Optional.of(response);
        }
    }

    public void save(DistributedTask task, TaskResponse response) throws IOException {
        validate(task, response);
        byte[] taskHash = taskFingerprint(task);
        var encoded = new ByteArrayOutputStream();
        MessageCodec.writeResponse(encoded, response);
        byte[] wire = encoded.toByteArray();
        writeAtomically(pathFor(task), data -> {
            data.writeInt(MAGIC);
            data.write(taskHash);
            data.write(sha256().digest(wire));
            data.write(wire);
        });
    }

    @FunctionalInterface
    private interface CheckpointWriter {
        void write(DataOutputStream data) throws IOException;
    }

    private void writeAtomically(Path target, CheckpointWriter writer) throws IOException {
        Path partial = Files.createTempFile(directory, "checkpoint-", ".tmp");
        try {
            try (var channel = FileChannel.open(partial, StandardOpenOption.WRITE);
                 var data = new DataOutputStream(Channels.newOutputStream(channel))) {
                writer.write(data);
                data.flush();
                channel.force(true);
            }
            Files.move(partial, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(partial);
        }
    }

    private Path pathFor(DistributedTask task) {
        return directory.resolve(task.taskId() + ".bin");
    }

    private static void validate(DistributedTask task, TaskResponse response) throws IOException {
        if (!response.matchesTask(task) || !response.successful() || response.statistics() == null
                || response.statistics().totalLogs() != task.recordCount()) {
            throw new IOException("Unacceptable checkpoint response: " + task.taskId());
        }
    }

    private static byte[] taskFingerprint(DistributedTask task) throws IOException {
        var digest = sha256();
        try (var sink = new DigestOutputStream(OutputStream.nullOutputStream(), digest)) {
            MessageCodec.writeTask(sink, task);
        }
        return digest.digest();
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
