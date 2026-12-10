# Phase 20 performance dashboard

Generate the standalone HTML report from the published comparison and
profiling files. Create an output directory or use the existing Maven
target directory.

```powershell
python scripts/performance_dashboard.py results/phase-20/arqam java/target/performance-dashboard.html --comparison-csv java/target/performance-comparison.csv
python -m unittest discover -s scripts -p test_performance_dashboard.py
```

Open the HTML report, choose a dataset size to filter the engine charts,
and use **Print or save as PDF** to export the visible report. The CSV
keeps both dataset and security fingerprints, timing scope, configured
units and matched result status.

For regression screening, add `--baseline` and a previous matched
comparison CSV. Only rows with the same engine, input fingerprint,
security fingerprint, threshold, environment, timing scope and unit
configuration are compared. A change above 10% is a review prompt.

The engine comparison and the profiling archive contain separate runs.
JVM heap and GPU memory values are sampled observations. CPU usage is
normalized by available processors. TCP data measures loopback round
trips, and MPI residual includes work beyond communication. Missing
measurements are marked rather than plotted as zero.
