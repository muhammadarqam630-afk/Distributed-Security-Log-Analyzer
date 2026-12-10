package com.dsla.distributed.worker;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;

/** Counts accepted sockets across both queued and active connections. */
final class ConnectionQuota {
    private final int limit;
    private final Map<InetAddress, Integer> active = new HashMap<>();

    ConnectionQuota(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("Per-address connection limit must be positive");
        }
        this.limit = limit;
    }

    synchronized boolean acquire(InetAddress address) {
        int count = active.getOrDefault(address, 0);
        if (count >= limit) {
            return false;
        }
        active.put(address, count + 1);
        return true;
    }

    synchronized void release(InetAddress address) {
        active.computeIfPresent(address, (key, count) -> count == 1 ? null : count - 1);
    }
}
