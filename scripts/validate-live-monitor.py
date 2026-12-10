"""Exercise the live CLI while appending to and rotating a real temporary file."""

import argparse
import queue
import subprocess
import tempfile
import threading
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    if args.output.exists():
        parser.error("Output already exists")
    root = Path(__file__).resolve().parent.parent
    with tempfile.TemporaryDirectory() as temporary:
        path = Path(temporary) / "auth.csv"
        header = "timestamp,ip,username,status\n"
        path.write_text(header + "2026-12-10 00:00:00,192.0.2.1,alice,FAILED\n", encoding="utf-8")
        command = ["java", "-cp", str(root / "java/target/classes"), "com.dsla.app.Main",
                   "monitor", str(path), "--threshold", "2", "--queue", "1", "--poll-ms", "20",
                   "--run-seconds", "5"]
        with subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                              text=True, encoding="utf-8") as monitor:
            received = queue.Queue()
            capture = []

            def forward():
                for line in monitor.stdout:
                    capture.append(line)
                    received.put(line)

            reader = threading.Thread(target=forward, daemon=True)
            reader.start()
            try:
                with path.open("a", encoding="utf-8") as stream:
                    stream.write("2026-12-10 00:00:01,192.0.2.1,alice,FAILED\n")
                assert "BRUTE_FORCE_BURST" in received.get(timeout=4)
                path.rename(path.with_suffix(".old"))
                path.write_text(header + "2026-12-10 00:00:02,192.0.2.1,alice,SUCCESS\n"
                                "2026-12-10 00:00:03,192.0.2.1,bob,FAILED\n"
                                "malformed\n", encoding="utf-8")
                assert "SUCCESS_AFTER_FAILURES" in received.get(timeout=4)
                assert "PASSWORD_SPRAY" in received.get(timeout=4)
                assert monitor.wait(timeout=8) == 0
                reader.join(timeout=2)
            finally:
                if monitor.poll() is None:
                    monitor.kill()
                    monitor.wait()

    console = "".join(capture)
    assert "successful=1, failed=3, invalid=1, late=0, alerts=3" in console
    with args.output.open("x", encoding="utf-8") as output:
        output.write(console)
    print("LIVE MONITOR VALIDATION PASS")


if __name__ == "__main__":
    main()
