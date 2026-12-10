# Troubleshooting

| Symptom | Check |
| --- | --- |
| Maven cannot find the compiler | Run `java -version` and `mvn -version` in the same shell. Ensure Maven is using a JDK 17 or later. |
| CLI returns an unexpected input error | Confirm the four-column header, UTF-8 encoding, strict timestamps, and status values in the [input reference](detection-reference.md). |
| Worker never becomes healthy | Confirm the bind address, configured worker IP and ID, port, and TLS mode on both processes. Inspect heartbeat counters and the application audit log. |
| TLS certificate is rejected | Check validity, explicit trust, certificate key usage, worker IP SAN, and `urn:dsla:worker:<id>` SAN. |
| Checkpoint fails to resume | Confirm the input digest, job ID, analysis settings, and exclusive access to the directory. Use a fresh directory and job ID for a changed workload. |
| Monitor misses a partial row | Write a newline to finish the row. Check late-record and capacity-eviction counters. See the rotation limits in the [monitor guide](phase-18-realtime-monitoring.md). |
| MPI classes or launcher missing | Set `MPJ_HOME`, run the MPJ build script, and check that the Python launcher and MPJ runtime are accessible from the working directory. |
| CUDA cannot find the compiler or device | Build from the x64 Visual Studio developer shell. Verify `nvcc`, `nvidia-smi`, the GPU capability, and the executable path. |
| Nsight Compute reports `ERR_NVGPUCTRPERM` | Follow the permission instructions recorded with the [CUDA evidence](../results/phase-17/arqam/rtx4050-quick/validation.md). CUDA events and recorded Nsight Systems traces remain available. |
| Benchmark guard rejects a comparison | Use the same machine tag, JVM, flags, workload, security fingerprints, sampling interval, and trial count. |
| Package checksum is different | Download the ZIP and its matching sidecar from the same workflow run and verify again before extraction. |

Save the exact command, Git revision, test count, and relevant exit status when reporting a problem. Redact private credentials and production log contents.
