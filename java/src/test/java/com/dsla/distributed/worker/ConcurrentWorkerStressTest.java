package com.dsla.distributed.worker;

import com.dsla.distributed.coordinator.WorkerClient;
import com.dsla.distributed.model.WorkerEndpoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

@Timeout(20)
class ConcurrentWorkerStressTest {
    @Test
    void keepsConcurrentHeartbeatExchangesIsolated() throws Exception {
        var client = new WorkerClient(2000, 3000, 6000);
        var pool = Executors.newFixedThreadPool(6);
        try (var server = new WorkerServer("worker", InetAddress.getByName("127.0.0.1"), 0,
                4, 8, 2, 4000, 8000, 500)) {
            server.start();
            var endpoint = new WorkerEndpoint("worker", "127.0.0.1", server.port());
            var exchanges = new ArrayList<Future<?>>();
            for (int i = 0; i < 6; i++) {
                exchanges.add(pool.submit(() -> {
                    for (int j = 0; j < 20; j++) {
                        client.probe(endpoint);
                    }
                    return null;
                }));
            }
            for (var exchange : exchanges) {
                exchange.get(15, TimeUnit.SECONDS);
            }
            assertEquals(120, server.snapshot().acceptedConnections());
            assertEquals(0, server.snapshot().failedConnections());
            assertEquals(0, server.snapshot().rejectedConnections());
            assertTrue(server.snapshot().peakHandlers() <= 4);
        } finally {
            pool.shutdownNow();
        }
    }
}
