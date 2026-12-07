
package com.dsla.distributed;

import com.dsla.distributed.coordinator.WorkerRegistry;
import com.dsla.distributed.model.WorkerEndpoint;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import static org.junit.jupiter.api.Assertions.*;

class WorkerRegistryTest {

    private WorkerEndpoint worker(
            String id,
            int port) {

        return new WorkerEndpoint(
                id,
                "127.0.0.1",
                port
        );
    }

    private WorkerRegistry registry() {

        return new WorkerRegistry(
                List.of(
                        worker("a", 5001),
                        worker("b", 5002),
                        worker("c", 5003)
                )
        );
    }

    @Test
    void registersMultipleWorkers() {

        var registry = registry();

        assertEquals(
                3,
                registry.size()
        );
    }

    @Test
    void parsesCommaSeparatedConfiguration() {

        var registry = WorkerRegistry.parse(
                "a@127.0.0.1:5001,"
                + "b@127.0.0.1:5002,"
                + "c@192.168.1.20:5001"
        );

        assertEquals(
                3,
                registry.size()
        );

        assertEquals(
                "192.168.1.20",
                registry.get(2).host()
        );
    }

    @Test
    void preservesRegistrationOrder() {

        var registry = registry();

        assertEquals(
                "a",
                registry.get(0).workerId()
        );

        assertEquals(
                "b",
                registry.get(1).workerId()
        );

        assertEquals(
                "c",
                registry.get(2).workerId()
        );
    }

    @Test
    void supportsWorkerLookup() {

        var registry = registry();

        assertTrue(
                registry.containsWorker("b")
        );

        assertEquals(
                5002,
                registry.requireWorker("b")
                        .port()
        );
    }

    @Test
    void rejectsUnknownWorkerLookup() {

        var registry = registry();

        assertFalse(
                registry.containsWorker("missing")
        );

        assertThrows(
                NoSuchElementException.class,

                () -> registry.requireWorker(
                        "missing"
                )
        );
    }

    @Test
    void rejectsDuplicateWorkerIdentifiers() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerRegistry(
                        List.of(
                                worker("a", 5001),
                                worker("a", 5002)
                        )
                )
        );
    }

    @Test
    void rejectsDuplicateNetworkEndpoints() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerRegistry(
                        List.of(
                                worker("a", 5001),
                                worker("b", 5001)
                        )
                )
        );
    }

    @Test
    void rejectsEmptyRegistry() {

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerRegistry(
                        List.of()
                )
        );
    }

    @Test
    void rejectsTooManyWorkers() {

        List<WorkerEndpoint> workers =
                new ArrayList<>();

        for (int i = 0; i < 65; i++) {

            workers.add(
                    worker(
                            "worker-" + i,
                            5000 + i
                    )
            );
        }

        assertThrows(
                IllegalArgumentException.class,

                () -> new WorkerRegistry(
                        workers
                )
        );
    }

    @Test
    void acceptsMaximumWorkerCount() {

        List<WorkerEndpoint> workers =
                new ArrayList<>();

        for (int i = 0; i < 64; i++) {

            workers.add(
                    worker(
                            "worker-" + i,
                            5000 + i
                    )
            );
        }

        assertEquals(
                64,

                new WorkerRegistry(workers)
                        .size()
        );
    }

    @Test
    void protectsRegistryFromExternalChanges() {

        var workers = new ArrayList<>(
                List.of(
                        worker("a", 5001)
                )
        );

        var registry =
                new WorkerRegistry(workers);

        workers.clear();

        assertEquals(
                1,
                registry.size()
        );

        assertThrows(
                UnsupportedOperationException.class,

                () -> registry.endpoints()
                              .clear()
        );
    }

    @Test
    void supportsCyclicSelection() {

        var registry = registry();

        String[] expected = {
                "a", "b", "c",
                "a", "b", "c"
        };

        for (int i = 0;
             i < expected.length;
             i++) {

            assertEquals(
                    expected[i],

                    registry.cyclicEndpoint(i)
                            .workerId()
            );
        }

        assertThrows(
                IllegalArgumentException.class,

                () -> registry.cyclicEndpoint(-1)
        );
    }

    @Test
    void rejectsInvalidConfiguration() {

        for (String configuration :
                new String[]{
                        "",
                        " ",
                        ",",
                        "a@127.0.0.1:5001,",
                        "a@127.0.0.1:5001,,"
                }) {

            assertThrows(
                    IllegalArgumentException.class,

                    () -> WorkerRegistry.parse(
                            configuration
                    )
            );
        }
    }
}
