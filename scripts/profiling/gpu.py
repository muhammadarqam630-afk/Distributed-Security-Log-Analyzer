"""Collect NVIDIA device telemetry during a benchmark process."""

from contextlib import contextmanager
import csv
from pathlib import Path
import subprocess
import tempfile


FIELDS = ("timestamp", "index", "name", "utilization.gpu", "utilization.memory", "memory.used", "power.draw")
HEADER = ("sample_time", "device_index", "device_name", "gpu_percent", "memory_controller_percent",
          "memory_used_mib", "power_watts")


def samples(lines):
    for row in csv.reader(lines, skipinitialspace=True):
        if not row:
            continue
        if len(row) != len(FIELDS):
            raise ValueError("Unexpected NVIDIA telemetry fields")
        yield ["" if item in {"[N/A]", "N/A", "[Not Supported]"} else item for item in row]


@contextmanager
def capture(output: Path, interval_ms=200):
    if not 50 <= interval_ms <= 1000:
        raise ValueError("GPU sampling interval must be between 50 and 1000 ms")
    if output.exists():
        raise FileExistsError(output)
    query = ["nvidia-smi", f"--query-gpu={','.join(FIELDS)}", "--format=csv,noheader,nounits",
             f"--loop-ms={interval_ms}"]
    with tempfile.TemporaryFile(mode="w+", encoding="utf-8") as raw, tempfile.TemporaryFile(
            mode="w+", encoding="utf-8") as errors:
        process = subprocess.Popen(query, stdout=raw, stderr=errors)
        try:
            yield
        finally:
            if process.poll() is None:
                process.terminate()
            try:
                process.wait(timeout=5)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()
        raw.seek(0)
        rows = list(samples(raw))
        if not rows:
            errors.seek(0)
            raise RuntimeError("NVIDIA telemetry returned no samples: " + errors.read(512).strip())
        with output.open("x", encoding="utf-8", newline="") as stream:
            writer = csv.writer(stream)
            writer.writerow(HEADER)
            writer.writerows(rows)
