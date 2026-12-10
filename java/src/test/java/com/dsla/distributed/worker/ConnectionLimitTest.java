package com.dsla.distributed.worker;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.model.WorkerEndpoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.net.InetAddress;
import java.net.Socket;
import java.time.Duration;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class ConnectionLimitTest {
    @Test
    void rejectsAdditionalSocketsFromTheSameAddressAndReusesCapacity() throws Exception {
        var loopback = InetAddress.getByName("127.0.0.1");
        try (var server = new WorkerServer("worker", loopback, 0, 2, 4, 2,
                4000, 6000, 500, null, 1)) {
            server.start();
            try (var first = new Socket(loopback, server.port())) {
                await(() -> server.snapshot().openConnections() == 1);
                try (var second = new Socket(loopback, server.port())) {
                    await(() -> server.snapshot().rejectedConnections() == 1);
                    assertEquals(1, server.snapshot().openConnections());
                }
            }
            await(() -> server.snapshot().openConnections() == 0);
            new WorkerClient().probe(new WorkerEndpoint("worker", "127.0.0.1", server.port()));
        }
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long start = System.nanoTime();
        while (!condition.getAsBoolean() && System.nanoTime() - start < Duration.ofSeconds(2).toNanos()) {
            Thread.sleep(5);
        }
        assertTrue(condition.getAsBoolean());
    }
}
