# Phase 16 MPI transport and scaling

MPJ Express uses non-blocking point-to-point transfers for framed tasks and responses. Rank zero posts remote tasks and response headers before processing its local task. It waits for requests before reusing their buffers and checks received payload sizes before decoding them.

The startup and validation broadcasts distribute shared configuration and the validation outcome. A single scatter sends each rank its task count and the shared round count. Deployment identity and rank measurements use gathers. The run checks exact global record and task totals with Allreduce and uses Reduce to find peak rank compute time. The existing full security comparison still governs whether the run publishes a successful result.

The default `equal` allocation and explicit comma-separated capacities remain supported. The `adaptive` policy starts with equal weights and smooths observed per-rank compute throughput into next-run capacities. Ranks without usable measurements retain their prior weights. The `--max-task-bytes` option bounds actual encoded task frames while preserving the record limit and contiguous input coverage. Response frames keep the protocol's original bounds.

## Run the experiments

Build the optional MPJ classes with JDK 17 and MPJ Express before invoking the launchers. From the repository root:

~~~powershell
powershell -NoProfile -File scripts/phase7/build.ps1
$input = 'results/phase-10/arqam/matched-20261208T155622-6ab0054c/n10000/input.csv'
python scripts/phase7/scaling.py --strong-input $input --weak-records-per-rank 2500 --output java/target/mpi-scaling --ranks 1 2 4 --warmups 2 --runs 5 --chunk 256 --max-task-bytes 16384 --weights adaptive
python scripts/phase7/message_sizes.py --input $input --output java/target/mpi-message-sizes --ranks 2 --warmups 2 --runs 5 --cap 4096 16384 65536
~~~

Strong scaling holds total input constant. Weak scaling holds input per rank constant. Rank traces record CPU call time spent posting and waiting for point-to-point traffic, time spent in Scatter and the two reductions, and the largest observed frame sizes. These per-rank intervals can overlap. They do not sum to end-to-end wall time.

Codex assisted with implementation, experiments, tests, and documentation. Muhammad Arqam is the Git author and committer.
