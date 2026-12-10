# Mahnoor's DSLA development tracker

This tracks implementation and acceptance evidence for phases 13–22. The
commit allocations are planning estimates. A phase is ready for review when
its changes and acceptance evidence are available.

The Windows baseline at `02585ba` passed 902 Maven tests with zero
failures, errors, or skips. The Phase 13 branch at `18e1030`
passed 905 tests with zero failures, errors, or skips.

| Phase and planned commits | Implementation and acceptance work | Current evidence or dependency |
| --- | --- | --- |
| 13, 20 | Advanced analytics dashboard, rule and severity views, sortable risk scores, search, account and IP profiles, login and threat statistics, visualization for spray, distributed brute force, recovery logins and unusual login times | Existing Swing integration and report fixtures. Verify interactions and capture an actual advanced run. |
| 14, 15 | Compare original and optimized detection, sweep thread counts, analyze worker distribution and JVM memory, calculate timing, speedup, efficiency and throughput, export CSV and graphs, test cross-partition correctness | Existing four-mode, heap, workload and optimized-detector CSVs. Complete comparison graphs and benchmark regression checks. |
| 15, 20 | Show worker identity, availability, heartbeats, health and workload, task progress and completion, failures and disconnections, reassignment, checkpoint and recovery, refresh and performance | Local desktop runs use the monitored scheduler. Add live Swing views, failure and recovery validation, and execution evidence. |
| 16, 15 | Compare blocking and non-blocking, broadcast, scatter, gather, reduce and allreduce, rank workload, communication overhead and overlap, strong and weak scaling, graphs and automated reports | Arqam's MPI implementation and existing two-computer evidence. Record the topology for each new run and run new LAN cases on two reachable hosts. |
| 17, 15 | Validate and import GPU evidence, compare stream overlap, H2D and D2H, pinned and pageable memory, block and grid settings, kernel time, GPU use and memory, throughput and CPU comparison | Use Arqam's published native NVIDIA evidence for supported fields. Additional comparisons need corresponding real measurements. |
| 18, 25 | Integrate streaming backend into Swing, show events, auth totals, suspicious targets, alerts, trends and sliding windows, add file input, start, stop, supported pause and resume, search, filters, connection state and notifications | Arqam's live-monitor backend is on main. Verify bounded storage and EDT updates in integration and stress tests. |
| 19, 15 | Add detection thresholds, windows and supported risk settings, validate input and TLS certificate settings, configure worker authentication, mask sensitive fields and view searchable audit records | Arqam's secure backend is on main. Validate the integration and credential handling with controlled fixtures. |
| 20, 20 | Visualize elapsed time, speedup, efficiency, throughput, CPU, memory, GC, network, MPI and CUDA, show dataset scaling and regression indicators, provide comparison tables and CSV, HTML and chart exports | Arqam's profiling backend is on main. Label dataset, environment, timing scope, units and limits in reports. |
| 21, 20 | Test Swing initialization and navigation, configuration, invalid and boundary inputs, filters, search, export, error paths, EDT use, cleanup, stress and stability | Exercise all seven engines on available runtimes and record Windows and cross-machine results separately. Preserve existing tests. |
| 22, 15 | Update contributions, user and subsystem manuals, workflow diagrams, benchmark conclusions, real screenshots, traceability, troubleshooting, installation and demo instructions, individual PowerPoint and final validation | Depends on implemented phases and genuine execution evidence. Document the work and evidence attributable to each contributor. |

For each phase, record the branch and commit, full Maven results, targeted
tests, reproduction steps, hardware limits and review state. Preserve
existing branches and commits. Attribute new assistant-authored changes
to the assistant and disclose AI assistance.
