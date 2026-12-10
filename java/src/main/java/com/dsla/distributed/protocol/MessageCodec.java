
package com.dsla.distributed.protocol;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

public final class MessageCodec {
    private static final int UUID_BYTES = 2 * Long.BYTES;
    private static final int MAX_WIRE_STRING = Integer.BYTES + ProtocolConstants.MAX_STRING_BYTES;
    private static final int MAX_TASK_PAYLOAD = UUID_BYTES + 5 * Integer.BYTES + 1
            + ProtocolConstants.MAX_RECORDS_PER_TASK * (1 + 4 * MAX_WIRE_STRING);
    private static final int MAX_STATISTICS = 4 * Integer.BYTES
            + 2 * (Integer.BYTES + ProtocolConstants.MAX_MAP_ENTRIES * (MAX_WIRE_STRING + Integer.BYTES));
    private static final int MAX_RESPONSE_PAYLOAD = UUID_BYTES + 2 * Integer.BYTES + MAX_WIRE_STRING
            + 2 + Long.BYTES + Math.max(MAX_STATISTICS, MAX_WIRE_STRING);

    private MessageCodec() {
    }

    // ===========================
    // PUBLIC TASK ENCODING
    // ===========================

    public static void writeTask(
            OutputStream output,
            DistributedTask task)
            throws IOException {

        byte[] payload = encodePayload(data -> {

            writeUuid(data, task.taskId());

            data.writeInt(task.startIndex());

            data.writeByte(task.mode().wireCode());

            data.writeInt(task.parallelism());

            data.writeInt(task.taskThreshold());

            data.writeInt(task.failureThreshold());

            data.writeInt(task.recordCount());

            for (NetworkLogRecord record
                    : task.records()) {

                writeRecord(data, record);
            }
        });

        writeFrame(
                output,
                ProtocolConstants.TASK_MESSAGE,
                payload
        );
    }

    // ===========================
    // PUBLIC TASK DECODING
    // ===========================

    public static DistributedTask readTask(
            InputStream input)
            throws IOException {

        byte[] payload = readFrame(
                input,
                ProtocolConstants.TASK_MESSAGE
        );

        return decodeTask(payload);
    }

    public sealed interface WorkerRequest permits TaskRequest, HeartbeatRequest {}

    public record TaskRequest(DistributedTask task) implements WorkerRequest {}

    public record HeartbeatRequest(UUID nonce) implements WorkerRequest {}

    public record HeartbeatResponse(UUID nonce, String workerId) {}

    public static void writeHeartbeatRequest(OutputStream output, UUID nonce) throws IOException {
        writeFrame(output, ProtocolConstants.HEARTBEAT_REQUEST, encodePayload(data -> writeUuid(data, nonce)));
    }

    public static void writeHeartbeatResponse(OutputStream output, UUID nonce, String workerId)
            throws IOException {
        require(isHeartbeatWorkerId(workerId), "Invalid heartbeat worker identifier");
        writeFrame(output, ProtocolConstants.HEARTBEAT_RESPONSE, encodePayload(data -> {
            writeUuid(data, nonce);
            writeString(data, workerId);
        }));
    }

    public static HeartbeatResponse readHeartbeatResponse(InputStream input) throws IOException {
        byte[] payload = readFrame(input, ProtocolConstants.HEARTBEAT_RESPONSE);
        try (DataInputStream data = payloadInput(payload)) {
            UUID nonce = readUuid(data);
            String workerId = readString(data);
            require(isHeartbeatWorkerId(workerId), "Invalid heartbeat worker identifier");
            requireExhausted(data);
            return new HeartbeatResponse(nonce, workerId);
        } catch (EOFException truncated) {
            throw new ProtocolException("Truncated heartbeat response", truncated);
        }
    }

    private static boolean isHeartbeatWorkerId(String value) {
        return value != null && value.matches("[A-Za-z0-9._-]{1,64}");
    }

    public static WorkerRequest readWorkerRequest(InputStream input) throws IOException {
        Frame frame = readFrame(input, ProtocolConstants.TASK_MESSAGE, ProtocolConstants.HEARTBEAT_REQUEST);
        if (frame.type() == ProtocolConstants.TASK_MESSAGE) {
            return new TaskRequest(decodeTask(frame.payload()));
        }

        try (DataInputStream data = payloadInput(frame.payload())) {
            UUID nonce = readUuid(data);
            requireExhausted(data);
            return new HeartbeatRequest(nonce);
        }
    }

    private static DistributedTask decodeTask(byte[] payload) throws IOException {
        try (DataInputStream data =
                     payloadInput(payload)) {

            UUID taskId = readUuid(data);

            int startIndex = data.readInt();

            ProcessingMode mode =
                    ProcessingMode.fromWireCode(
                            data.readUnsignedByte()
                    );

            int parallelism = data.readInt();

            int taskThreshold = data.readInt();

            int failureThreshold = data.readInt();

            int count = data.readInt();

            require(
                    count >= 1
                    && count <= ProtocolConstants
                                    .MAX_RECORDS_PER_TASK,
                    "Invalid task record count"
            );

            require(
                    startIndex >= 0
                    && parallelism >= 1
                    && parallelism <= ProtocolConstants
                                        .MAX_PARALLELISM
                    && taskThreshold >= 1
                    && failureThreshold >= 1,
                    "Invalid task configuration"
            );

            Math.addExact(startIndex, count);

            List<NetworkLogRecord> records =
                    new ArrayList<>(count);

            for (int i = 0; i < count; i++) {

                records.add(readRecord(data));
            }

            requireExhausted(data);

            return new DistributedTask(
                    taskId,
                    startIndex,
                    mode,
                    parallelism,
                    taskThreshold,
                    failureThreshold,
                    records
            );

        } catch (EOFException e) {

            throw new ProtocolException(
                    "Truncated task payload",
                    e
            );

        } catch (IllegalArgumentException
                 | ArithmeticException
                 | NullPointerException e) {

            throw new ProtocolException(
                    "Invalid task payload",
                    e
            );
        }
    }

    // ===========================
    // PUBLIC RESPONSE ENCODING
    // ===========================

    public static void writeResponse(
            OutputStream output,
            TaskResponse response)
            throws IOException {

        byte[] payload = encodePayload(data -> {

            writeUuid(data, response.taskId());

            data.writeInt(response.startIndex());

            data.writeInt(response.recordCount());

            writeString(data, response.workerId());

            data.writeByte(
                    response.mode().wireCode()
            );

            writeBoolean(
                    data,
                    response.successful()
            );

            data.writeLong(
                    response.processingNanos()
            );

            if (response.successful()) {

                writeStatistics(
                        data,
                        response.statistics()
                );

            } else {

                writeString(
                        data,
                        response.errorMessage()
                );
            }
        });

        writeFrame(
                output,
                ProtocolConstants.RESPONSE_MESSAGE,
                payload
        );
    }

    // ===========================
    // PUBLIC RESPONSE DECODING
    // ===========================

    public static TaskResponse readResponse(
            InputStream input)
            throws IOException {

        byte[] payload = readFrame(
                input,
                ProtocolConstants.RESPONSE_MESSAGE
        );

        try (DataInputStream data =
                     payloadInput(payload)) {

            UUID taskId = readUuid(data);

            int startIndex = data.readInt();

            int recordCount = data.readInt();

            String workerId = readString(data);

            ProcessingMode mode =
                    ProcessingMode.fromWireCode(
                            data.readUnsignedByte()
                    );

            boolean successful =
                    readBoolean(data);

            long processingNanos =
                    data.readLong();

            require(
                    startIndex >= 0
                    && recordCount >= 1
                    && recordCount <= ProtocolConstants
                                         .MAX_RECORDS_PER_TASK
                    && processingNanos >= 0,
                    "Invalid response metadata"
            );

            Math.addExact(
                    startIndex,
                    recordCount
            );

            PartialStatistics statistics = null;

            String errorMessage = null;

            if (successful) {

                statistics = readStatistics(
                        data,
                        recordCount
                );

            } else {

                errorMessage = readString(data);
            }

            requireExhausted(data);

            return new TaskResponse(
                    taskId,
                    startIndex,
                    recordCount,
                    workerId,
                    mode,
                    successful,
                    statistics,
                    errorMessage,
                    processingNanos
            );

        } catch (EOFException e) {

            throw new ProtocolException(
                    "Truncated response payload",
                    e
            );

        } catch (IllegalArgumentException
                 | ArithmeticException
                 | NullPointerException e) {

            throw new ProtocolException(
                    "Invalid response payload",
                    e
            );
        }
    }

    // ===========================
    // FRAME HEADER
    // ===========================

    private static void writeFrame(
            OutputStream output,
            int type,
            byte[] payload)
            throws IOException {

        require(
                payload.length > 0
                && payload.length
                   <= ProtocolConstants.MAX_PAYLOAD_BYTES,
                "Invalid payload length"
        );

        DataOutputStream data =
                new DataOutputStream(output);

        data.writeInt(
                ProtocolConstants.MAGIC
        );

        data.writeShort(
                ProtocolConstants.VERSION
        );

        data.writeByte(type);

        data.writeInt(payload.length);

        data.write(payload);

        data.flush();
    }

    private record Frame(int type, byte[] payload) {}

    private static byte[] readFrame(InputStream input, int expectedType) throws IOException {
        return readFrame(input, expectedType, expectedType).payload();
    }

    private static Frame readFrame(InputStream input, int expectedType, int alternateType)
            throws IOException {

        DataInputStream data =
                new DataInputStream(input);

        try {

            int magic = data.readInt();

            require(
                    magic == ProtocolConstants.MAGIC,
                    "Invalid protocol magic"
            );

            int version =
                    data.readUnsignedShort();

            require(
                    version == ProtocolConstants.VERSION,
                    "Unsupported protocol version: "
                            + version
            );

            int type =
                    data.readUnsignedByte();

            require(
                    type == expectedType || type == alternateType,
                    "Unexpected message type: " + type
            );

            int length = data.readInt();

            require(
                    length > 0
                    && length <= maximumPayload(type),
                    "Invalid payload length"
            );

            if (type == ProtocolConstants.HEARTBEAT_REQUEST) {
                require(length == UUID_BYTES, "Invalid heartbeat request length");
            }

            byte[] payload = new byte[length];

            data.readFully(payload);

            return new Frame(type, payload);

        } catch (EOFException e) {

            throw new ProtocolException(
                    "Incomplete protocol frame",
                    e
            );
        }
    }

    private static int maximumPayload(int type) {
        return switch (type) {
            case ProtocolConstants.TASK_MESSAGE -> MAX_TASK_PAYLOAD;
            case ProtocolConstants.RESPONSE_MESSAGE -> MAX_RESPONSE_PAYLOAD;
            case ProtocolConstants.HEARTBEAT_REQUEST -> UUID_BYTES;
            case ProtocolConstants.HEARTBEAT_RESPONSE -> UUID_BYTES + MAX_WIRE_STRING;
            default -> throw new IllegalArgumentException("Unknown message type");
        };
    }

    // ===========================
    // PAYLOAD HELPERS
    // ===========================

    @FunctionalInterface
    private interface PayloadWriter {

        void write(DataOutputStream data)
                throws IOException;
    }

    private static byte[] encodePayload(
            PayloadWriter writer)
            throws IOException {

        ByteArrayOutputStream buffer =
                new ByteArrayOutputStream();

        OutputStream bounded =
                new OutputStream() {

            private void check(int count)
                    throws ProtocolException {

                require(
                        (long) buffer.size() + count
                        <= ProtocolConstants
                                .MAX_PAYLOAD_BYTES,
                        "Encoded payload exceeds limit"
                );
            }

            @Override
            public void write(int value)
                    throws IOException {

                check(1);

                buffer.write(value);
            }

            @Override
            public void write(
                    byte[] values,
                    int offset,
                    int count)
                    throws IOException {

                java.util.Objects.checkFromIndexSize(
                        offset,
                        count,
                        values.length
                );

                check(count);

                buffer.write(
                        values,
                        offset,
                        count
                );
            }
        };

        DataOutputStream data =
                new DataOutputStream(bounded);

        writer.write(data);

        data.flush();

        return buffer.toByteArray();
    }

    private static DataInputStream payloadInput(
            byte[] payload) {

        return new DataInputStream(
                new ByteArrayInputStream(payload)
        );
    }

    private static void require(
            boolean condition,
            String message)
            throws ProtocolException {

        if (!condition) {

            throw new ProtocolException(message);
        }
    }

    private static void requireExhausted(
            DataInputStream data)
            throws IOException {

        require(
                data.available() == 0,
                "Unexpected trailing payload bytes"
        );
    }

    // ===========================
    // UUID ENCODING
    // ===========================

    private static void writeUuid(
            DataOutputStream data,
            UUID id)
            throws IOException {

        data.writeLong(
                id.getMostSignificantBits()
        );

        data.writeLong(
                id.getLeastSignificantBits()
        );
    }

    private static UUID readUuid(
            DataInputStream data)
            throws IOException {

        return new UUID(
                data.readLong(),
                data.readLong()
        );
    }

    // ===========================
    // STRICT BOOLEAN ENCODING
    // ===========================

    private static void writeBoolean(
            DataOutputStream data,
            boolean value)
            throws IOException {

        data.writeByte(value ? 1 : 0);
    }

    private static boolean readBoolean(
            DataInputStream data)
            throws IOException {

        int value = data.readUnsignedByte();

        require(
                value == 0 || value == 1,
                "Invalid boolean encoding"
        );

        return value == 1;
    }

    // ===========================
    // BOUNDED UTF-8 STRINGS
    // ===========================

    private static void writeString(
            DataOutputStream data,
            String value)
            throws IOException {

        if (value == null) {

            data.writeInt(-1);

            return;
        }

        try {

            require(
                    value.length() <= ProtocolConstants
                                        .MAX_STRING_BYTES,
                    "String exceeds character limit"
            );

            ByteBuffer encoded =
                    StandardCharsets.UTF_8
                        .newEncoder()
                        .onMalformedInput(
                                CodingErrorAction.REPORT
                        )
                        .onUnmappableCharacter(
                                CodingErrorAction.REPORT
                        )
                        .encode(
                                CharBuffer.wrap(value)
                        );

            int length = encoded.remaining();

            require(
                    length <= ProtocolConstants
                                .MAX_STRING_BYTES,
                    "String exceeds byte limit"
            );

            byte[] bytes = new byte[length];

            encoded.get(bytes);

            data.writeInt(length);

            data.write(bytes);

        } catch (CharacterCodingException e) {

            throw new ProtocolException(
                    "Invalid UTF-8 source string",
                    e
            );
        }
    }

    private static String readString(
            DataInputStream data)
            throws IOException {

        int length = data.readInt();

        if (length == -1) {

            return null;
        }

        require(
                length >= 0
                && length <= ProtocolConstants
                                .MAX_STRING_BYTES,
                "Invalid string length"
        );

        byte[] bytes = new byte[length];

        data.readFully(bytes);

        try {

            return StandardCharsets.UTF_8
                    .newDecoder()
                    .onMalformedInput(
                            CodingErrorAction.REPORT
                    )
                    .onUnmappableCharacter(
                            CodingErrorAction.REPORT
                    )
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();

        } catch (CharacterCodingException e) {

            throw new ProtocolException(
                    "Malformed UTF-8 string",
                    e
            );
        }
    }

    // ===========================
    // NETWORK LOG RECORD
    // ===========================

    private static void writeRecord(
            DataOutputStream data,
            NetworkLogRecord record)
            throws IOException {

        writeBoolean(
                data,
                record.present()
        );

        if (record.present()) {

            writeString(
                    data,
                    record.timestamp()
            );

            writeString(
                    data,
                    record.ipAddress()
            );

            writeString(
                    data,
                    record.username()
            );

            writeString(
                    data,
                    record.status()
            );
        }
    }

    private static NetworkLogRecord readRecord(
            DataInputStream data)
            throws IOException {

        if (!readBoolean(data)) {

            return NetworkLogRecord.absent();
        }

        return NetworkLogRecord.of(

                readString(data),

                readString(data),

                readString(data),

                readString(data)
        );
    }

    // ===========================
    // PARTIAL STATISTICS
    // ===========================

    private static void writeStatistics(
            DataOutputStream data,
            PartialStatistics statistics)
            throws IOException {

        require(
                statistics.totalLogs()
                <= ProtocolConstants.MAX_RECORDS_PER_TASK,
                "Statistics exceed task size limit"
        );

        data.writeInt(
                statistics.totalLogs()
        );

        data.writeInt(
                statistics.successfulLogins()
        );

        data.writeInt(
                statistics.failedLogins()
        );

        data.writeInt(
                statistics.invalidLogs()
        );

        writeMap(
                data,
                statistics.failuresByIp()
        );

        writeMap(
                data,
                statistics.failuresByUsername()
        );
    }

    private static PartialStatistics readStatistics(
            DataInputStream data,
            int expectedRecords)
            throws IOException {

        int total = data.readInt();

        int successful = data.readInt();

        int failed = data.readInt();

        int invalid = data.readInt();

        require(
                total == expectedRecords
                && successful >= 0
                && failed >= 0
                && invalid >= 0
                && (long) successful
                    + failed
                    + invalid == total,
                "Invalid partial statistics"
        );

        Map<String, Integer> failuresByIp =
                readMap(data, failed);

        Map<String, Integer> failuresByUsername =
                readMap(data, failed);

        return new PartialStatistics(
                total,
                successful,
                failed,
                invalid,
                failuresByIp,
                failuresByUsername
        );
    }

    // ===========================
    // FAILURE MAP ENCODING
    // ===========================

    private static void writeMap(
            DataOutputStream data,
            Map<String, Integer> map)
            throws IOException {

        require(
                map.size()
                <= ProtocolConstants.MAX_MAP_ENTRIES,
                "Failure map exceeds entry limit"
        );

        data.writeInt(map.size());

        // Stable ordering makes encoding reproducible.
        for (var entry :
                new TreeMap<>(map).entrySet()) {

            writeString(
                    data,
                    entry.getKey()
            );

            data.writeInt(
                    entry.getValue()
            );
        }
    }

    private static Map<String, Integer> readMap(
            DataInputStream data,
            int expectedFailures)
            throws IOException {

        int count = data.readInt();

        require(
                count >= 0
                && count <= ProtocolConstants
                                .MAX_MAP_ENTRIES
                && count <= expectedFailures,
                "Invalid failure-map entry count"
        );

        Map<String, Integer> result =
                new HashMap<>();

        long total = 0;

        for (int i = 0; i < count; i++) {

            String key = readString(data);

            int value = data.readInt();

            require(
                    key != null
                    && !key.trim().isEmpty(),
                    "Invalid failure-map key"
            );

            require(
                    value >= 1,
                    "Invalid failure-map value"
            );

            require(
                    result.putIfAbsent(key, value)
                    == null,
                    "Duplicate failure-map key"
            );

            total += value;

            require(
                    total <= expectedFailures,
                    "Failure-map count exceeds expected failures"
            );
        }

        require(
                total == expectedFailures,
                "Failure-map count mismatch"
        );

        return result;
    }
}
