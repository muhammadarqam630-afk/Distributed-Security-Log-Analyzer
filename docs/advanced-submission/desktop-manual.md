# DSLA desktop user manual

1. Launch the desktop from the repository root. See [installation and demonstration](install-and-demo.md).
2. Open **Log analysis**, select an authentication CSV and set its failure threshold. Choose an engine and start the analysis.
3. Use **Dashboard** to check authentication counts and alerts. Open **Threat detection** for filters, risk scores and target summaries.
4. Use **Workers** to inspect local TCP analysis and **Live monitoring** to follow a growing file.
5. Use **Benchmarks** for a comparison on one dataset and **Reports** to export verified results or run evidence.
6. Open **Runtime settings** to inspect MPI and CUDA prerequisites.

The seven standard engines are sequential, multithreaded, producer-consumer, Fork/Join, TCP workers, MPI and CUDA. Sequential advanced detection adds scored rules and is available in the analysis form. Comparative benchmarks use the standard findings for all selected engines.
