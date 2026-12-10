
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
import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MessageCodecTest {

    @Test
    void acceptsTheLargestTaskAllowedByTheWireSchema() throws Exception {
        String fullField = "x".repeat(ProtocolConstants.MAX_STRING_BYTES);
        var fullRecord = NetworkLogRecord.of(fullField, fullField, fullField, fullField);
        var task = new DistributedTask(UUID.randomUUID(), 0, ProcessingMode.SEQUENTIAL, 1, 1, 5,
                Collections.nCopies(ProtocolConstants.MAX_RECORDS_PER_TASK, fullRecord));
        assertEquals(task, MessageCodec.readTask(new ByteArrayInputStream(encodeTask(task))));
    }

    @Test
    void validatesHeartbeatWorkerIdentifiersBeforeWritingFrames() throws Exception {
        var output = new ByteArrayOutputStream();
        var nonce = UUID.randomUUID();
        for (String invalid : java.util.Arrays.asList(null, "", "a\nb", "x".repeat(65))) {
            assertThrows(ProtocolException.class,
                    () -> MessageCodec.writeHeartbeatResponse(output, nonce, invalid));
        }
        assertEquals(0, output.size());
        MessageCodec.writeHeartbeatResponse(output, nonce, "worker-01");
        assertEquals(new MessageCodec.HeartbeatResponse(nonce, "worker-01"),
                MessageCodec.readHeartbeatResponse(new ByteArrayInputStream(output.toByteArray())));
    }

    private DistributedTask task(
            ProcessingMode mode) {

        return new DistributedTask(
                UUID.randomUUID(),
                100,
                mode,
                4, 16, 5,
                List.of(
                        NetworkLogRecord.of(
                                "2026-12-07 09:00:00",
                                "192.168.1.10",
                                "admin",
                                "FAILED"
                        ),
                        NetworkLogRecord.of(
                                "2026-12-07 09:00:01",
                                "192.168.1.20",
                                "user",
                                "SUCCESS"
                        ),
                        NetworkLogRecord.absent()
                )
        );
    }

    private byte[] encodeTask(
            DistributedTask task)
            throws Exception {

        ByteArrayOutputStream output =
                new ByteArrayOutputStream();

        MessageCodec.writeTask(output, task);

        return output.toByteArray();
    }

    private DistributedTask decodeTask(
            byte[] bytes)
            throws Exception {

        return MessageCodec.readTask(
                new ByteArrayInputStream(bytes)
        );
    }

    private PartialStatistics statistics() {

        return new PartialStatistics(
                3, 1, 1, 1,
                Map.of("192.168.1.10", 1),
                Map.of("admin", 1)
        );
    }

    @Test
    void sequentialTaskRoundTrips()
            throws Exception {

        var task =
                task(ProcessingMode.SEQUENTIAL);

        assertEquals(
                task,
                decodeTask(encodeTask(task))
        );
    }

    @Test
    void multithreadedTaskRoundTrips()
            throws Exception {

        var task =
                task(ProcessingMode.MULTITHREADED);

        assertEquals(
                task,
                decodeTask(encodeTask(task))
        );
    }

    @Test
    void forkJoinTaskRoundTrips()
            throws Exception {

        var task =
                task(ProcessingMode.FORK_JOIN);

        assertEquals(
                task,
                decodeTask(encodeTask(task))
        );
    }

    @Test
    void preservesUnicodeFields()
            throws Exception {

        var task = new DistributedTask(
                UUID.randomUUID(),
                0,
                ProcessingMode.SEQUENTIAL,
                1, 16, 5,
                List.of(
                        NetworkLogRecord.of(
                                "timestamp",
                                "ip",
                                "\u0627\u0631\u0642\u0645",
                                "FAILED"
                        )
                )
        );

        assertEquals(
                task,
                decodeTask(encodeTask(task))
        );
    }

    @Test
    void preservesNullAndEmptyFields()
            throws Exception {

        var task = new DistributedTask(
                UUID.randomUUID(),
                0,
                ProcessingMode.SEQUENTIAL,
                1, 16, 5,
                List.of(
                        NetworkLogRecord.of(
                                null,
                                "",
                                null,
                                "UNKNOWN"
                        ),
                        NetworkLogRecord.absent()
                )
        );

        assertEquals(
                task,
                decodeTask(encodeTask(task))
        );
    }

    @Test
    void successfulResponseRoundTrips()
            throws Exception {

        var response = TaskResponse.success(
                task(ProcessingMode.SEQUENTIAL),
                "worker-a",
                statistics(),
                125_000
        );

        var output =
                new ByteArrayOutputStream();

        MessageCodec.writeResponse(
                output,
                response
        );

        var decoded = MessageCodec.readResponse(
                new ByteArrayInputStream(
                        output.toByteArray()
                )
        );

        assertEquals(response, decoded);
    }

    @Test
    void failedResponseRoundTrips()
            throws Exception {

        var response = TaskResponse.failure(
                task(ProcessingMode.FORK_JOIN),
                "worker-b",
                "Analysis failed",
                250_000
        );

        var output =
                new ByteArrayOutputStream();

        MessageCodec.writeResponse(
                output,
                response
        );

        assertEquals(
                response,

                MessageCodec.readResponse(
                        new ByteArrayInputStream(
                                output.toByteArray()
                        )
                )
        );
    }

    @Test
    void validatesFrameHeader()
            throws Exception {

        byte[] bytes = encodeTask(
                task(ProcessingMode.SEQUENTIAL)
        );

        ByteBuffer header =
                ByteBuffer.wrap(bytes);

        assertEquals(
                ProtocolConstants.MAGIC,
                header.getInt()
        );

        assertEquals(
                ProtocolConstants.VERSION,
                header.getShort()
        );

        assertEquals(
                ProtocolConstants.TASK_MESSAGE,
                header.get()
        );

        assertEquals(
                bytes.length
                    - ProtocolConstants.HEADER_BYTES,
                header.getInt()
        );
    }

    @Test
    void supportsMultipleFramesOnOneStream()
            throws Exception {

        var first =
                task(ProcessingMode.SEQUENTIAL);

        var second =
                task(ProcessingMode.FORK_JOIN);

        var output =
                new ByteArrayOutputStream();

        MessageCodec.writeTask(output, first);

        MessageCodec.writeTask(output, second);

        var input =
                new ByteArrayInputStream(
                        output.toByteArray()
                );

        assertEquals(
                first,
                MessageCodec.readTask(input)
        );

        assertEquals(
                second,
                MessageCodec.readTask(input)
        );

        assertEquals(0, input.available());
    }

    @Test
    void supportsMaximumRecordCount()
            throws Exception {

        var record = NetworkLogRecord.of(
                "2026-12-07 09:00:00",
                "ip",
                "admin",
                "FAILED"
        );

        var task = new DistributedTask(
                UUID.randomUUID(),
                0,
                ProcessingMode.MULTITHREADED,
                4, 16, 5,
                Collections.nCopies(
                        4096,
                        record
                )
        );

        assertEquals(
                task,
                decodeTask(encodeTask(task))
        );
    }

    @Test
    void supportsFragmentedReads()
            throws Exception {

        var task =
                task(ProcessingMode.SEQUENTIAL);

        byte[] bytes = encodeTask(task);

        var input =
                new ByteArrayInputStream(bytes) {

            @Override
            public synchronized int read(
                    byte[] buffer,
                    int offset,
                    int length) {

                return super.read(
                        buffer,
                        offset,
                        Math.min(length, 2)
                );
            }
        };

        assertEquals(
                task,
                MessageCodec.readTask(input)
        );
    }

    @Test
    void encodingIsDeterministic()
            throws Exception {

        var task =
                task(ProcessingMode.FORK_JOIN);

        assertArrayEquals(
                encodeTask(task),
                encodeTask(task)
        );
    }

    @Test
    void rejectsMalformedUnicodeDuringEncoding() {

        var task = new DistributedTask(
                UUID.randomUUID(),
                0,
                ProcessingMode.SEQUENTIAL,
                1, 16, 5,
                List.of(
                        NetworkLogRecord.of(
                                null,
                                null,
                                "\uD800",
                                null
                        )
                )
        );

        assertThrows(
                ProtocolException.class,
                () -> encodeTask(task)
        );
    }
}
