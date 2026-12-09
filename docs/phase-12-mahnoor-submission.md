# Phase 12 — Final validation and submission

1. Verify both students' merged work is present in `main`, with a clean tree and expected Git authorship. Preserve any local-only commits. Do not force push or squash individual development history.
2. Run the accelerated installer from the repository root. It validates prior source compatibility and rejects unrelated changes or file conflicts. It runs Maven regression tests and Python evidence tests before source commits. It packages the Java app, optionally verifies real MPI integration, runs or imports actual measurements, produces graphs, and commits only observed evidence groups.
3. Review the generated `documentation/traceability.md` and `documentation/results.md`. A completed script is not a guarantee that every original instructor requirement has been met. Specifically, check MPI LAN execution, full CUDA evidence normalization, matched timing scope, and existing Phase 6 omissions. Do not claim a seven-engine matched comparison if the traceability report is partial.
4. Save actual execution screenshots for the final run if required, and commit them by explicit filenames. Screenshots must be genuine. The generated PowerPoint is based on the observed evidence and may be supplemented with actual screenshots. No screenshot is synthesized.
5. Push `mahnoor/phase-8-12-finalization` and create one PR into `main`; Arqam reviews and merges using a merge commit. Keep shared README changes coordinated; link the final session report after review. No existing README is overwritten automatically.
6. On both computers synchronize `main` with `git pull --ff-only origin main`, verify identical `git rev-parse HEAD`, run `mvn -f java/pom.xml clean test`, record actual test count, and check `git status`. Count `git rev-list --count HEAD` and `git shortlog -sne HEAD`. The 1,000-commit target is a requirement, not a reason to fabricate changes. Report actual count and any shortfall.

## Demo sequence

- Show existing README, architecture and authorship.
- Show sequential and existing local/remote execution reports from the earlier phases.
- Run the unified MPI sample command documented in Phase 9 (fresh output directory), and show rank deployment and complete security equivalence.
- Show Arqam's actual GPU execution and its validated reports from his GPU computer; do not attempt native CUDA on Mahnoor's Intel GPU.
- Show generated comparison table and graphs, explain scope, speedup, efficiency, throughput and limitations.
- Show final regression result, actual commit history and requirement traceability.
