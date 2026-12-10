# Troubleshooting

| Symptom | Check |
| --- | --- |
| Desktop cannot find the repository | Start the JAR from the repository root so paths to Java and the sample datasets resolve. |
| Live monitor shows zero rows | Check the selected start position, CSV format and line terminators. Append a complete row after startup if following new rows. |
| Live notification appears late | Open **Live monitoring**, resume the display and check queue and backpressure values. |
| External worker TLS validation fails | Check PKCS#12 contents and password files, IP and worker ID certificate names, each peer’s trust store and the **Audit log**. |
| MPI is unavailable | Set MPJ_HOME, build the optional MPI classes and verify the Java and Python executables. |
| CUDA is unavailable | Build on a supported NVIDIA machine and select the actual native executable. Use [archived evidence](../phase-17-cuda-optimization.md) when demonstrating on an Intel-only computer. |
| Benchmark results cannot be compared | Use the same dataset hash, timing scope, settings and host. Review the measured fields in the generated report. |
