# DSLA workflows

## Verified batch analysis

```mermaid
flowchart LR
    A[Authentication CSV] --> B[Swing request]
    B --> C[Isolated Java child]
    C --> D[Selected processing engine]
    D --> E[Security result]
    E --> F[Fingerprint verification]
    F --> G[Dashboard and reports]
    D --> H[Worker telemetry]
    H --> I[Workers page]
```

The worker page receives bounded snapshots during local TCP execution. The report appears after result verification.

## Live analysis

```mermaid
flowchart LR
    A[Appended log rows] --> B[File follower and bounded queue]
    B --> C[Streaming detector]
    C --> D[Statistics and recent observations]
    D --> E[Swing refresh timer]
    E --> F[Events, alerts and charts]
```

Pausing display acts on the refresh path. The queue and detector remain active until the operator stops the session.
