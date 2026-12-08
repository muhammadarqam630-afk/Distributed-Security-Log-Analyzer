
package com.dsla.distributed.coordinator;

import com.dsla.distributed.model.WorkerEndpoint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

public final class WorkerRegistry {

    public static final int MAX_WORKERS = 64;

    private final List<WorkerEndpoint> workers;

    private final Map<String, WorkerEndpoint>
            workersById;

    public WorkerRegistry(
            List<WorkerEndpoint> endpoints) {

        Objects.requireNonNull(endpoints);

        if (endpoints.isEmpty()
                || endpoints.size() > MAX_WORKERS) {

            throw new IllegalArgumentException(
                    "Registry must contain between 1 and 64 workers"
            );
        }

        this.workers =
                List.copyOf(endpoints);

        Map<String, WorkerEndpoint> byId =
                new HashMap<>();

        Set<String> addresses =
                new HashSet<>();

        for (WorkerEndpoint endpoint
                : workers) {

            if (byId.putIfAbsent(
                    endpoint.workerId(),
                    endpoint
            ) != null) {

                throw new IllegalArgumentException(
                        "Duplicate worker identifier: "
                        + endpoint.workerId()
                );
            }

            if (!addresses.add(
                    endpoint.addressKey()
            )) {

                throw new IllegalArgumentException(
                        "Duplicate worker address: "
                        + endpoint.addressKey()
                );
            }
        }

        workersById =
                Map.copyOf(byId);
    }

    public static WorkerRegistry parse(
            String configuration) {

        if (configuration == null
                || configuration.isBlank()
                || configuration.length()
                   > MAX_WORKERS * 96) {

            throw new IllegalArgumentException(
                    "Invalid worker registry configuration"
            );
        }

        String[] specifications =
                configuration.split(",", -1);

        if (specifications.length
                > MAX_WORKERS) {

            throw new IllegalArgumentException(
                    "Too many registered workers"
            );
        }

        List<WorkerEndpoint> endpoints =
                new ArrayList<>();

        for (String specification
                : specifications) {

            endpoints.add(
                    WorkerEndpoint.parse(
                            specification
                    )
            );
        }

        return new WorkerRegistry(
                endpoints
        );
    }

    public List<WorkerEndpoint> endpoints() {

        return workers;
    }

    public int size() {

        return workers.size();
    }

    public WorkerEndpoint get(int index) {

        return workers.get(index);
    }

    public boolean containsWorker(
            String workerId) {

        return workerId != null
                && workersById.containsKey(
                        workerId
                );
    }

    public WorkerEndpoint requireWorker(
            String workerId) {

        Objects.requireNonNull(workerId);

        WorkerEndpoint endpoint =
                workersById.get(workerId);

        if (endpoint == null) {

            throw new NoSuchElementException(
                    "Unknown worker: " + workerId
            );
        }

        return endpoint;
    }

    public WorkerEndpoint cyclicEndpoint(
            int index) {

        if (index < 0) {

            throw new IllegalArgumentException(
                    "Worker selection index cannot be negative"
            );
        }

        return workers.get(
                index % workers.size()
        );
    }
}
