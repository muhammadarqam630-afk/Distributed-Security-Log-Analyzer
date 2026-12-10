"""Run the packaged Java application against the bundled sample."""

import argparse
from pathlib import Path
import subprocess
import tempfile

from verify import verified_payload


def smoke(archive):
    _, payload = verified_payload(archive)
    with tempfile.TemporaryDirectory() as directory:
        root = Path(directory)
        jar = root / "dsla.jar"
        sample = root / "auth-example.csv"
        jar.write_bytes(payload[jar.name])
        sample.write_bytes(payload[sample.name])
        command = ["java", "-jar", str(jar)]
        batch = subprocess.run([*command, str(sample)], cwd=root, check=True,
                               capture_output=True, text=True, timeout=30)
        live = subprocess.run([*command, "monitor", str(sample), "--threshold", "2", "--run-seconds", "1"],
                              cwd=root, check=True, capture_output=True, text=True, timeout=30)
        if "Failed Logins: 2" not in batch.stdout:
            raise ValueError("Packaged batch analysis did not classify the sample as expected")
        if "BRUTE_FORCE_BURST" not in live.stdout or "failed=2" not in live.stdout:
            raise ValueError("Packaged monitor did not emit the expected sample alert")
    print("DSLA_PACKAGED_BATCH_PASS")
    print("DSLA_PACKAGED_MONITOR_PASS")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    args = parser.parse_args()
    smoke(args.archive)


if __name__ == "__main__":
    main()
