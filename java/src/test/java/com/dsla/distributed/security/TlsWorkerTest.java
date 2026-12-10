package com.dsla.distributed.security;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.model.DistributedTask;
import com.dsla.distributed.model.NetworkLogRecord;
import com.dsla.distributed.model.ProcessingMode;
import com.dsla.distributed.model.WorkerEndpoint;
import com.dsla.distributed.worker.WorkerServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetAddress;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.io.IOException;
import javax.net.ssl.SSLHandshakeException;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(30)
class TlsWorkerTest {
    @TempDir Path directory;

    @Test
    void usesMutualTlsForHeartbeatsAndDistributedTasks() throws Exception {
        var worker = TlsFixtures.identity(directory, "worker", "127.0.0.1", "serverAuth");
        var coordinator = TlsFixtures.identity(directory, "coordinator", "127.0.0.1", "clientAuth");
        var serverTls = new TlsTransport(worker.trusts(directory.resolve("worker-trust.p12"),
                coordinator.certificate()));
        var clientTls = new TlsTransport(coordinator.trusts(directory.resolve("coordinator-trust.p12"),
                worker.certificate()));
        try (var server = new WorkerServer("worker", InetAddress.getByName("127.0.0.1"),
                0, 2, 4, 2, 3000, 8000, 1000, serverTls)) {
            server.start();
            var client = WorkerClient.secure(3000, 3000, 8000, clientTls);
            var endpoint = new WorkerEndpoint("worker", "127.0.0.1", server.port());
            client.probe(endpoint);
            var other = new WorkerEndpoint("other-worker", "127.0.0.1", server.port());
            var rejected = assertThrows(SSLHandshakeException.class, () -> client.probe(other));
            assertTrue(rejected.getMessage().contains("worker ID"));
            var task = new DistributedTask(UUID.randomUUID(), 0, ProcessingMode.SEQUENTIAL,
                    1, 1, 5, List.of(NetworkLogRecord.of("2026-12-10 00:00:00",
                    "192.0.2.1", "alice", "FAILED")));
            var response = client.exchange(endpoint, task);
            assertTrue(response.successful());
            assertTrue(response.matchesTask(task));
        }
    }

    @Test
    void rejectsUntrustedClientsAndAWorkerCertificateForAnotherAddress() throws Exception {
        var worker = TlsFixtures.identity(directory, "worker", "127.0.0.1", "serverAuth");
        var wrongAddress = TlsFixtures.identity(directory, "other", "127.0.0.2", "serverAuth");
        var coordinator = TlsFixtures.identity(directory, "coordinator", "127.0.0.1", "clientAuth");
        var untrusted = TlsFixtures.identity(directory, "untrusted", "127.0.0.1", "clientAuth");
        var loopback = InetAddress.getByName("127.0.0.1");
        var serverTls = new TlsTransport(worker.trusts(directory.resolve("worker-trust.p12"),
                coordinator.certificate()));
        var untrustedTls = new TlsTransport(untrusted.trusts(directory.resolve("untrusted-trust.p12"),
                worker.certificate()));
        try (var server = new WorkerServer("worker", loopback, 0, 2, 4, 2, 3000, 8000, 1000, serverTls)) {
            server.start();
            var endpoint = new WorkerEndpoint("worker", "127.0.0.1", server.port());
            assertThrows(IOException.class, () -> WorkerClient.secure(2000, 3000, 6000, untrustedTls).probe(endpoint));
            assertThrows(IOException.class, () -> new WorkerClient(2000, 3000, 6000).probe(endpoint));
        }

        var wrongAddressTls = new TlsTransport(wrongAddress.trusts(directory.resolve("other-trust.p12"),
                coordinator.certificate()));
        var trustsWrongAddress = new TlsTransport(coordinator.trusts(directory.resolve("coordinator-trust.p12"),
                wrongAddress.certificate()));
        try (var server = new WorkerServer("other", loopback, 0, 2, 4, 2, 3000, 8000, 1000, wrongAddressTls)) {
            server.start();
            var endpoint = new WorkerEndpoint("other", "127.0.0.1", server.port());
            assertThrows(SSLHandshakeException.class,
                    () -> WorkerClient.secure(2000, 3000, 6000, trustsWrongAddress).probe(endpoint));
        }
    }
}
