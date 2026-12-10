# Distributed and Live Runtime Flows

## Authenticated distributed task exchange

```mermaid
sequenceDiagram
    participant C as Coordinator
    participant W as Worker
    C->>W: Establish TLS and exchange certificates
    W-->>C: Present worker certificate
    Note over C,W: Verify trust and role. Coordinator checks worker IP and ID.
    C->>W: Send a task or heartbeat
    W-->>C: Return indexed result or matching heartbeat
    C->>C: Check identity, task coverage and statistics
    Note over C: Retry unavailable work within policy
```

The monitored coordinator waits for authenticated health probes before scheduling newly registered endpoints. Checkpoint reuse requires the matching job and input. Worker shutdown drains work within the configured grace period, then closes remaining sockets.

## Live log processing

```mermaid
flowchart LR
    File["Growing or rotated file"] --> Follow["Bounded file reads and UTF-8 framing"]
    Follow --> Decode["Shared CSV decoder"]
    Decode --> Queue["Bounded queue"]
    Queue --> Work["Ordered batches and independent live rule lanes"]
    Work --> Snapshot["Immutable statistics snapshot"]
    Work --> Events["Ordered alert callbacks"]
    Queue -. Backpressure .-> Follow
```

The monitor preserves source order within a timestamp, reports late records separately, and publishes analysis results after a bounded batch. GUI callers dispatch callback work to their UI thread. A slow callback fills the queue and slows the reader.

See the [reliability guide](phase-15-distributed-reliability.md), [TLS deployment guide](phase-19-backend-security.md), and [monitor backend guide](phase-18-realtime-monitoring.md).
