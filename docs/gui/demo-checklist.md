# Desktop GUI submission and evidence checklist

Record only checks actually executed on your computer. The installer preserves Maven and desktop validation evidence under `results/gui/`.

| Check | Evidence to capture |
|---|---|
| Full Java regression suite | Actual Maven test count; zero failures/errors/skips |
| Backend integration | `DSLA_DESKTOP_BACKEND_PASS checks=24` |
| GUI startup | Initial dashboard without synthetic data |
| Sample analysis | PASS status; 112 records and 9 alerts at threshold 5 |
| Threats | Actual alert table and rule filter |
| Security report | Actual report text and successful export |
| Live comparison | Real benchmark medians, scope and matching security fingerprints |
| Runtime inventory | Actual prerequisite status |
| MPI GUI on installed Windows MPJ host | Verified four-rank sample output; multicore only |
| CUDA GUI on NVIDIA host | Actual native execution and complete fingerprint match |
| Java TCP external-worker demo | Optional; actual authorized worker connection |
| Git verification | Both computers on same merged revision; actual commit count |

Do not label optional checks as passed merely because source code exists. The GUI does not change the earlier omitted manual Phase 6 experiments or unverified two-host MPI requirement. Existing Phase 10 comparable CUDA evidence remains separate from desktop startup-inclusive timings.

Arqam owns the execution backend and deployment packaging. Mahnoor owns the Swing UI, dashboard, alert/report viewer, benchmark UI and visible smoke validation. Both review merged code and execute tests locally.
