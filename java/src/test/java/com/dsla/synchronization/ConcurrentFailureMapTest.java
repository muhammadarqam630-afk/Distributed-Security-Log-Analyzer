package com.dsla.synchronization;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.ArrayList;
import java.util.List;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(15)
class ConcurrentFailureMapTest {

    @Test
    void countsRepeatedFailures() {

        ConcurrentFailureMap map =
                new ConcurrentFailureMap();

        map.recordFailure("203.0.113.50");

        map.recordFailure("203.0.113.50");

        assertEquals(
            2,
            map.getCount("203.0.113.50")
        );
    }

    @Test
    void unknownKeyReturnsZero() {

        ConcurrentFailureMap map =
                new ConcurrentFailureMap();

        assertEquals(0, map.getCount("unknown"));
    }

    @Test
    void concurrentUpdatesRemainAccurate()
            throws Exception {

        ConcurrentFailureMap map =
                new ConcurrentFailureMap();

        ExecutorService pool =
                Executors.newFixedThreadPool(8);

        try {

            List<Future<?>> futures =
                    new ArrayList<>();

            for (int worker = 0; worker < 8; worker++) {

                futures.add(
                    pool.submit(() -> {

                        for (int i = 0; i < 10000; i++) {

                            map.recordFailure("admin");
                        }
                    })
                );
            }

            for (Future<?> future : futures) {

                future.get();
            }

        } finally {

            pool.shutdownNow();
        }

        assertEquals(
            80000,
            map.getCount("admin")
        );
    }

    @Test
    void snapshotCannotBeModified() {

        ConcurrentFailureMap map =
                new ConcurrentFailureMap();

        map.recordFailure("admin");

        assertThrows(
            UnsupportedOperationException.class,

            () -> map.snapshot().put("admin", 100)
        );
    }
}