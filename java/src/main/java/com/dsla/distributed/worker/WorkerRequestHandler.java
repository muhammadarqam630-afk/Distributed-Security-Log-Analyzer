
package com.dsla.distributed.worker;

import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.TaskResponse;

import com.dsla.distributed.protocol.MessageCodec;
import com.dsla.distributed.protocol.ProtocolConstants;
import com.dsla.distributed.protocol.ProtocolException;
import com.dsla.distributed.security.TlsTransport;

import java.io.IOException;

import java.net.Socket;
import java.net.SocketTimeoutException;

import java.nio.charset.StandardCharsets;

import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLSocket;

public final class WorkerRequestHandler {

    public enum Outcome {

        SUCCESS,

        HEARTBEAT,

        TASK_FAILED,

        PROTOCOL_REJECTED,
        TLS_REJECTED,

        CONNECTION_TIMEOUT,

        CONNECTION_FAILED,

        INTERRUPTED
    }

    private final String workerId;

    private final WorkerAnalyzer analyzer;

    private final int readTimeoutMs;

    public WorkerRequestHandler(
            String workerId,
            WorkerAnalyzer analyzer,
            int readTimeoutMs) {

        if (workerId == null
                || workerId.isBlank()
                || workerId.getBytes(
                        StandardCharsets.UTF_8
                   ).length
                   > ProtocolConstants.MAX_STRING_BYTES) {

            throw new IllegalArgumentException(
                    "Invalid worker identifier"
            );
        }

        if (readTimeoutMs < 1) {

            throw new IllegalArgumentException(
                    "Read timeout must be positive"
            );
        }

        this.workerId = workerId;

        this.analyzer =
                Objects.requireNonNull(analyzer);

        this.readTimeoutMs = readTimeoutMs;
    }

    public Outcome handle(Socket socket) {

        Objects.requireNonNull(socket);

        UUID taskId = null;

        try (Socket connection = socket) {

            connection.setSoTimeout(
                    readTimeoutMs
            );

            connection.setTcpNoDelay(true);
            if (connection instanceof SSLSocket secure) {
                TlsTransport.authenticateCoordinator(secure);
            }

            var request = MessageCodec.readWorkerRequest(connection.getInputStream());
            if (request instanceof MessageCodec.HeartbeatRequest heartbeat) {
                MessageCodec.writeHeartbeatResponse(connection.getOutputStream(), heartbeat.nonce(), workerId);
                return Outcome.HEARTBEAT;
            }

            DistributedTask task = ((MessageCodec.TaskRequest) request).task();

            taskId = task.taskId();

            long start = System.nanoTime();

            TaskResponse response;

            try {

                var statistics =
                        analyzer.analyze(task);

                response = TaskResponse.success(
                        task,
                        workerId,
                        statistics,
                        elapsed(start)
                );

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                log(
                        taskId,
                        "INTERRUPTED"
                );

                return Outcome.INTERRUPTED;

            } catch (CancellationException e) {

                log(
                        taskId,
                        "CANCELLED"
                );

                return Outcome.INTERRUPTED;

            } catch (IllegalArgumentException e) {

                response = TaskResponse.failure(
                        task,
                        workerId,
                        "Task configuration or input rejected",
                        elapsed(start)
                );

            } catch (RuntimeException e) {

                response = TaskResponse.failure(
                        task,
                        workerId,
                        "Worker processing failed",
                        elapsed(start)
                );
            }

            MessageCodec.writeResponse(
                    connection.getOutputStream(),
                    response
            );

            log(
                    taskId,
                    "mode=" + task.mode()
                    + " records=" + task.recordCount()
                    + " successful=" + response.successful()
                    + " processingMs="
                    + response.processingMilliseconds()
            );

            return response.successful()
                    ? Outcome.SUCCESS
                    : Outcome.TASK_FAILED;

        } catch (SSLException e) {
            log(taskId, "TLS_REJECTED");
            return Outcome.TLS_REJECTED;
        } catch (ProtocolException e) {

            log(
                    taskId,
                    "PROTOCOL_REJECTED"
            );

            return Outcome.PROTOCOL_REJECTED;

        } catch (SocketTimeoutException e) {

            log(
                    taskId,
                    "CONNECTION_TIMEOUT"
            );

            return Outcome.CONNECTION_TIMEOUT;

        } catch (IOException e) {

            log(
                    taskId,
                    "CONNECTION_FAILED"
            );

            return Outcome.CONNECTION_FAILED;
        }
    }

    private static long elapsed(long start) {

        return Math.max(
                0L,
                System.nanoTime() - start
        );
    }

    private void log(
            UUID taskId,
            String message) {

        System.out.println(
                "[WORKER " + workerId + "] "
                + "task="
                + (taskId == null ? "-" : taskId)
                + " " + message
        );
    }
}
