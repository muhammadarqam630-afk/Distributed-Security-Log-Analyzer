
package com.dsla.distributed;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.PartialStatistics;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.TaskResponse;

import com.dsla.distributed.protocol.MessageCodec;
import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.protocol.ProtocolException;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MalformedMessageTest {

    private static final int HEADER = 11;

    private DistributedTask task() {

        return new DistributedTask(
                UUID.randomUUID(),
                0,
                ProcessingMode.SEQUENTIAL,
                1, 16, 5,
                List.of(
                        NetworkLogRecord.of(
                                "T",
                                "IP",
                                "U",
                                "FAILED"
                        )
                )
        );
    }

    private byte[] validTask()
            throws Exception {

        var output =
                new ByteArrayOutputStream();

        MessageCodec.writeTask(
                output,
                task()
        );

        return output.toByteArray();
    }

    private void rejectTask(
            byte[] bytes) {

        assertThrows(
                ProtocolException.class,

                () -> MessageCodec.readTask(
                        new ByteArrayInputStream(
                                bytes
                        )
                )
        );
    }

    private void rejectResponse(
            byte[] bytes) {

        assertThrows(
                ProtocolException.class,

                () -> MessageCodec.readResponse(
                        new ByteArrayInputStream(
                                bytes
                        )
                )
        );
    }

    private byte[] validResponse()
            throws Exception {

        var statistics =
                new PartialStatistics(
                        1, 0, 1, 0,
                        Map.of("IP", 1),
                        Map.of("U", 1)
                );

        var response = TaskResponse.success(
                task(),
                "worker-a",
                statistics,
                100
        );

        var output =
                new ByteArrayOutputStream();

        MessageCodec.writeResponse(
                output,
                response
        );

        return output.toByteArray();
    }

    private int statisticsOffset(
            byte[] response) {

        int workerLength =
                ByteBuffer.wrap(response)
                    .getInt(HEADER + 24);

        return HEADER
                + 24
                + 4
                + workerLength
                + 1
                + 1
                + 8;
    }

    @Test
    void rejectsIncorrectMagic()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes).putInt(0, 0);

        rejectTask(bytes);
    }

    @Test
    void rejectsUnsupportedVersion()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putShort(4, (short) 99);

        rejectTask(bytes);
    }

    @Test
    void rejectsUnknownMessageType()
            throws Exception {

        byte[] bytes = validTask();

        bytes[6] = 99;

        rejectTask(bytes);
    }

    @Test
    void rejectsResponseReadAsTask()
            throws Exception {

        rejectTask(validResponse());
    }

    @Test
    void rejectsNegativePayloadLength()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(7, -1);

        rejectTask(bytes);
    }

    @Test
    void rejectsZeroPayloadLength()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(7, 0);

        rejectTask(bytes);
    }

    @Test
    void rejectsOversizedPayloadLength()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        7,
                        ProtocolConstants
                            .MAX_PAYLOAD_BYTES + 1
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsTruncatedHeader()
            throws Exception {

        rejectTask(
                Arrays.copyOf(
                        validTask(), 5
                )
        );
    }

    @Test
    void rejectsTruncatedFrame()
            throws Exception {

        byte[] bytes = validTask();

        rejectTask(
                Arrays.copyOf(
                        bytes,
                        bytes.length - 1
                )
        );
    }

    @Test
    void rejectsTrailingPayloadBytes()
            throws Exception {

        byte[] original = validTask();

        byte[] bytes = Arrays.copyOf(
                original,
                original.length + 1
        );

        ByteBuffer.wrap(bytes)
                .putInt(
                        7,
                        bytes.length - HEADER
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsUnknownTaskMode()
            throws Exception {

        byte[] bytes = validTask();

        bytes[HEADER + 20] = 99;

        rejectTask(bytes);
    }

    @Test
    void rejectsInvalidParallelism()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        HEADER + 21,
                        33
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsZeroTaskThreshold()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        HEADER + 25,
                        0
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsNegativeFailureThreshold()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        HEADER + 29,
                        -1
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsNegativeRecordCount()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        HEADER + 33,
                        -1
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsOversizedRecordCount()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        HEADER + 33,
                        4097
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsInvalidBoolean()
            throws Exception {

        byte[] bytes = validTask();

        bytes[HEADER + 37] = 2;

        rejectTask(bytes);
    }

    @Test
    void rejectsOversizedString()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        HEADER + 38,
                        257
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsInvalidNegativeStringLength()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        HEADER + 38,
                        -2
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsMalformedUtf8()
            throws Exception {

        byte[] bytes = validTask();

        // Replace the one-byte timestamp
        // with an invalid UTF-8 byte.
        bytes[HEADER + 42] = (byte) 0xFF;

        rejectTask(bytes);
    }

    @Test
    void rejectsRangeOverflow()
            throws Exception {

        byte[] bytes = validTask();

        ByteBuffer.wrap(bytes)
                .putInt(
                        HEADER + 16,
                        Integer.MAX_VALUE
                );

        rejectTask(bytes);
    }

    @Test
    void rejectsIncorrectResponseTotal()
            throws Exception {

        byte[] bytes = validResponse();

        ByteBuffer.wrap(bytes)
                .putInt(
                        statisticsOffset(bytes),
                        2
                );

        rejectResponse(bytes);
    }

    @Test
    void rejectsOversizedFailureMap()
            throws Exception {

        byte[] bytes = validResponse();

        ByteBuffer.wrap(bytes)
                .putInt(
                        statisticsOffset(bytes) + 16,
                        4097
                );

        rejectResponse(bytes);
    }

    @Test
    void rejectsNegativeFailureMapSize()
            throws Exception {

        byte[] bytes = validResponse();

        ByteBuffer.wrap(bytes)
                .putInt(
                        statisticsOffset(bytes) + 16,
                        -1
                );

        rejectResponse(bytes);
    }

    @Test
    void rejectsDuplicateFailureMapKeys()
            throws Exception {

        var payloadBuffer =
                new ByteArrayOutputStream();

        var payload =
                new DataOutputStream(
                        payloadBuffer
                );

        UUID id = UUID.randomUUID();

        payload.writeLong(
                id.getMostSignificantBits()
        );

        payload.writeLong(
                id.getLeastSignificantBits()
        );

        payload.writeInt(0);

        payload.writeInt(2);

        writeString(payload, "worker-a");

        payload.writeByte(1);

        payload.writeByte(1);

        payload.writeLong(100);

        // Statistics:
        // total=2, success=0, failed=2, invalid=0.
        payload.writeInt(2);
        payload.writeInt(0);
        payload.writeInt(2);
        payload.writeInt(0);

        // Duplicate IP keys.
        payload.writeInt(2);

        writeString(payload, "IP");
        payload.writeInt(1);

        writeString(payload, "IP");
        payload.writeInt(1);

        // Username failure map.
        payload.writeInt(1);

        writeString(payload, "U");
        payload.writeInt(2);

        payload.flush();

        byte[] body =
                payloadBuffer.toByteArray();

        var frameBuffer =
                new ByteArrayOutputStream();

        var frame =
                new DataOutputStream(frameBuffer);

        frame.writeInt(
                ProtocolConstants.MAGIC
        );

        frame.writeShort(
                ProtocolConstants.VERSION
        );

        frame.writeByte(
                ProtocolConstants.RESPONSE_MESSAGE
        );

        frame.writeInt(body.length);

        frame.write(body);

        frame.flush();

        rejectResponse(
                frameBuffer.toByteArray()
        );
    }

    private static void writeString(
            DataOutputStream data,
            String value)
            throws Exception {

        byte[] bytes = value.getBytes(
                java.nio.charset
                    .StandardCharsets.UTF_8
        );

        data.writeInt(bytes.length);

        data.write(bytes);
    }
}
