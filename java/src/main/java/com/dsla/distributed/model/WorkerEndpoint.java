
package com.dsla.distributed.model;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;

public record WorkerEndpoint(
        String workerId,
        String host,
        int port) {

    public WorkerEndpoint {

        if (workerId == null
                || !workerId.matches(
                        "[A-Za-z0-9._-]{1,64}"
                )) {

            throw new IllegalArgumentException(
                    "Worker ID must contain 1 to 64 letters, digits, dots, underscores or hyphens"
            );
        }

        byte[] address = parseIPv4(host);

        int first = Byte.toUnsignedInt(
                address[0]
        );

        // Reject unspecified/reserved first octet,
        // multicast and higher reserved ranges.
        if (first == 0 || first >= 224) {

            throw new IllegalArgumentException(
                    "Worker endpoint must be a unicast IPv4 address"
            );
        }

        if (port < 1 || port > 65535) {

            throw new IllegalArgumentException(
                    "Worker port must be between 1 and 65535"
            );
        }
    }

    public static WorkerEndpoint parse(
            String specification) {

        if (specification == null) {

            throw new IllegalArgumentException(
                    "Worker specification cannot be null"
            );
        }

        String[] identity =
                specification.trim()
                             .split("@", -1);

        if (identity.length != 2) {

            throw new IllegalArgumentException(
                    "Use worker-id@IPv4-address:port"
            );
        }

        String[] address =
                identity[1].split(":", -1);

        if (address.length != 2
                || !address[1].matches(
                        "[0-9]{1,5}"
                )) {

            throw new IllegalArgumentException(
                    "Invalid worker address or port"
            );
        }

        int port = Integer.parseInt(
                address[1]
        );

        return new WorkerEndpoint(
                identity[0],
                address[0],
                port
        );
    }

    public InetSocketAddress socketAddress() {

        try {

            InetAddress address =
                    InetAddress.getByAddress(
                            parseIPv4(host)
                    );

            return new InetSocketAddress(
                    address,
                    port
            );

        } catch (UnknownHostException e) {

            throw new IllegalStateException(
                    "Validated IPv4 address became invalid",
                    e
            );
        }
    }

    public String addressKey() {

        return host + ":" + port;
    }

    private static byte[] parseIPv4(
            String host) {

        if (host == null) {

            throw new IllegalArgumentException(
                    "Worker address cannot be null"
            );
        }

        String[] parts =
                host.split("\\.", -1);

        if (parts.length != 4) {

            throw new IllegalArgumentException(
                    "Expected numeric IPv4 address"
            );
        }

        byte[] address = new byte[4];

        for (int i = 0; i < 4; i++) {

            // Reject ambiguous leading zeros.
            if (!parts[i].matches(
                    "0|[1-9][0-9]{0,2}"
            )) {

                throw new IllegalArgumentException(
                        "Invalid IPv4 address component"
                );
            }

            int value =
                    Integer.parseInt(parts[i]);

            if (value > 255) {

                throw new IllegalArgumentException(
                        "IPv4 component exceeds 255"
                );
            }

            address[i] = (byte) value;
        }

        return address;
    }

    @Override
    public String toString() {

        return workerId + "@" + addressKey();
    }
}
