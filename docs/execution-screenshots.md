# Execution Screenshots

The archived screenshots below show earlier live executions. Use the linked run evidence for their precise scope.

| Capture | What the terminal shows |
| --- | --- |
| [CUDA smoke test](screenshots/phase-08/arqam/01-cuda-smoke-test.png) | An RTX 4050 Laptop GPU running a 1,024-thread smoke case with zero validation errors. |
| [Mahnoor's four-rank MPI run](screenshots/phase-07/mahnoor-mpi-four-ranks.png) | MPJ results checked against the sequential reference, with four ranks on the same host. |
| [Arqam's batch-engine validation](screenshots/final/arqam/01-seven-engine-equivalence.png) | Six engines evaluated together and separate four-rank MPI results for the same two sample datasets. |

The Phase 22 [execution logs and measurements](../results/phase-22/arqam/) come from fresh command-line runs.

## Manual captures for the final demonstration

| Capture | Display during capture |
| --- | --- |
| Desktop Security Operations Center | A real sample analysis, active engine, result summary, and selected threat detail using the [demo checklist](gui/demo-checklist.md) |
| Live monitor | A synthetic append or rotation, one generated alert, and the final live snapshot |
| Optional two-computer MPI rerun | The allocation hostnames and verified output on both participating machines |
| Release candidate | The hosted CI and packaging results linked to the reviewed revision |

Use the actual output of a running system. Record the commands and revision beside each capture and keep credentials and unrelated log contents outside the capture.
