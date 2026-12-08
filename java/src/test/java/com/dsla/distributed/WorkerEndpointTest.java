
package com.dsla.distributed;

import com.dsla.distributed.model.WorkerEndpoint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorkerEndpointTest {

    @Test
    void constructsValidEndpoint() {

        var endpoint = new WorkerEndpoint(
                "worker-a",
                "127.0.0.1",
                5001
        );

        assertEquals(
                "worker-a",
                endpoint.workerId()
        );

        assertEquals(
                "127.0.0.1",
                endpoint.host()
        );

        assertEquals(5001, endpoint.port());
    }

    @Test
    void parsesCompleteSpecification() {

        var endpoint =
                WorkerEndpoint.parse(
                        "worker-a@192.168.1.20:5001"
                );

        assertEquals(
                "worker-a",
                endpoint.workerId()
        );

        assertEquals(
                "192.168.1.20",
                endpoint.host()
        );
    }

    @Test
    void createsResolvedSocketAddress() {

        var endpoint = WorkerEndpoint.parse(
                "worker-a@127.0.0.1:5001"
        );

        var address =
                endpoint.socketAddress();

        assertFalse(
                address.isUnresolved()
        );

        assertEquals(
                "127.0.0.1",
                address.getAddress()
                       .getHostAddress()
        );

        assertEquals(
                5001,
                address.getPort()
        );
    }

    @Test
    void supportsValidBoundaryPorts() {

        assertDoesNotThrow(
                () -> new WorkerEndpoint(
                        "worker-a",
                        "127.0.0.1",
                        1
                )
        );

        assertDoesNotThrow(
                () -> new WorkerEndpoint(
                        "worker-b",
                        "127.0.0.1",
                        65535
                )
        );
    }

    @Test
    void rejectsInvalidPorts() {

        for (int port :
                new int[]{-1, 0, 65536}) {

            assertThrows(
                    IllegalArgumentException.class,

                    () -> new WorkerEndpoint(
                            "worker-a",
                            "127.0.0.1",
                            port
                    )
            );
        }
    }

    @Test
    void rejectsInvalidWorkerIdentifiers() {

        for (String id :
                new String[]{
                        "",
                        " ",
                        "worker a",
                        "worker@a",
                        "a".repeat(65)
                }) {

            assertThrows(
                    IllegalArgumentException.class,

                    () -> new WorkerEndpoint(
                            id,
                            "127.0.0.1",
                            5001
                    )
            );
        }
    }

    @Test
    void rejectsMalformedIPv4Addresses() {

        for (String address :
                new String[]{
                        "",
                        "localhost",
                        "127.0.1",
                        "127.0.0.01",
                        "127.0.0.256",
                        "127.-1.0.1",
                        "127.0.0.1.2",
                        "::1"
                }) {

            assertThrows(
                    IllegalArgumentException.class,

                    () -> new WorkerEndpoint(
                            "worker-a",
                            address,
                            5001
                    )
            );
        }
    }

    @Test
    void rejectsUnspecifiedAndMulticastAddresses() {

        for (String address :
                new String[]{
                        "0.0.0.0",
                        "224.0.0.1",
                        "255.255.255.255"
                }) {

            assertThrows(
                    IllegalArgumentException.class,

                    () -> new WorkerEndpoint(
                            "worker-a",
                            address,
                            5001
                    )
            );
        }
    }

    @Test
    void rejectsMalformedSpecifications() {

        for (String specification :
                new String[]{
                        "",
                        "worker-a",
                        "worker-a@127.0.0.1",
                        "worker-a@127.0.0.1:abc",
                        "worker-a@127.0.0.1:-1",
                        "worker-a@127.0.0.1:5001:2"
                }) {

            assertThrows(
                    IllegalArgumentException.class,

                    () -> WorkerEndpoint.parse(
                            specification
                    )
            );
        }
    }

    @Test
    void specificationRoundTrips() {

        var endpoint =
                new WorkerEndpoint(
                        "worker-a",
                        "127.0.0.1",
                        5001
                );

        assertEquals(
                endpoint,

                WorkerEndpoint.parse(
                        endpoint.toString()
                )
        );

        assertEquals(
                "127.0.0.1:5001",
                endpoint.addressKey()
        );
    }
}
