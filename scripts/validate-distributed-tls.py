"""Validate the worker and coordinator CLIs using disposable loopback TLS identities."""

import argparse
import os
from pathlib import Path
import re
import subprocess
import tempfile
import time


def keytool(*arguments):
    subprocess.run(["keytool", *map(str, arguments)], check=True, capture_output=True, timeout=20)


def identity(directory, name, usage, password):
    store = directory / f"{name}.p12"
    certificate = directory / f"{name}.cer"
    keytool("-genkeypair", "-alias", name, "-keyalg", "EC", "-groupname", "secp256r1",
            "-dname", f"CN={name}", "-validity", "7", "-storetype", "PKCS12",
            "-ext", f"SAN=ip:127.0.0.1,uri:urn:dsla:worker:{name}", "-ext", f"EKU={usage}",
            "-keystore", store, "-storepass:file", password, "-noprompt")
    if os.name != "nt":
        store.chmod(0o600)
    keytool("-exportcert", "-alias", name, "-keystore", store, "-storepass:file", password,
            "-file", certificate)
    return store, certificate


def environment(directory, name, store, peer_certificate, password):
    trust = directory / f"{name}-trust.p12"
    keytool("-importcert", "-alias", "peer", "-file", peer_certificate, "-keystore", trust,
            "-storetype", "PKCS12", "-storepass:file", password, "-noprompt")
    return dict(os.environ, DSLA_REQUIRE_TLS="true", DSLA_TLS_IDENTITY=str(store),
                DSLA_TLS_IDENTITY_PASSWORD_FILE=str(password), DSLA_TLS_TRUST=str(trust),
                DSLA_TLS_TRUST_PASSWORD_FILE=str(password))


def wait_for_worker(process, console):
    end = time.monotonic() + 15
    while time.monotonic() < end and process.poll() is None:
        output = console.read_text(encoding="utf-8", errors="replace")
        port = re.search(r"Listening port: (\d+)", output)
        if "WORKER READY" in output and port:
            return port.group(1)
        time.sleep(0.05)
    raise RuntimeError(console.read_text(encoding="utf-8", errors="replace"))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    parser.add_argument("--desktop", action="store_true", help="Also run the desktop child with the disposable stores")
    args = parser.parse_args()
    if args.output.exists():
        parser.error("Output already exists")
    root = Path(__file__).resolve().parent.parent
    java = ["java", "-cp", str(root / "java/target/classes")]
    with tempfile.TemporaryDirectory() as temporary:
        directory = Path(temporary)
        password = directory / "temporary-password"
        with os.fdopen(os.open(password, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600), "w") as stream:
            stream.write(os.urandom(18).hex())
        worker, worker_cert = identity(directory, "worker", "serverAuth", password)
        coordinator, coordinator_cert = identity(directory, "coordinator", "clientAuth", password)
        worker_env = environment(directory, "worker", worker, coordinator_cert, password)
        coordinator_env = environment(directory, "coordinator", coordinator, worker_cert, password)
        dataset = directory / "auth.csv"
        dataset.write_text("timestamp,ip,username,status\n"
                           "2026-12-10 00:00:00,192.0.2.1,alice,FAILED\n"
                           "2026-12-10 00:00:01,192.0.2.1,alice,SUCCESS\n", encoding="utf-8")
        console = directory / "worker.txt"
        with console.open("w", encoding="utf-8") as stream, subprocess.Popen(
                java + ["com.dsla.distributed.cli.WorkerMain", "127.0.0.1", "0", "worker"],
                env=worker_env, stdout=stream, stderr=subprocess.STDOUT) as worker_process:
            try:
                port = wait_for_worker(worker_process, console)
                command = java + ["com.dsla.distributed.cli.CoordinatorMain", "--dataset", str(dataset),
                                  "--verify", "--mode", "SEQUENTIAL", "--max-attempts", "1"]
                valid = subprocess.run(command + ["--workers", f"worker@127.0.0.1:{port}", "--monitor-workers"],
                                       env=coordinator_env, capture_output=True, text=True, timeout=20)
                denied = subprocess.run(command + ["--workers", f"wrong@127.0.0.1:{port}"],
                                        env=coordinator_env, capture_output=True, text=True, timeout=20)
                incomplete_env = {key: value for key, value in coordinator_env.items()
                                  if not key.startswith("DSLA_TLS_")}
                missing = subprocess.run(command + ["--workers", f"worker@127.0.0.1:{port}"],
                                         env=incomplete_env, capture_output=True, text=True, timeout=15)
                desktop = None
                if args.desktop:
                    tsv = directory / "workers.tsv"
                    tsv.write_text(f"worker\t127.0.0.1\t{port}\t1\n", encoding="utf-8")
                    classes = os.pathsep.join(str(root / "java/target" / folder) for folder in ("classes", "test-classes"))
                    desktop = subprocess.run(["java", "-cp", classes, "com.dsla.desktop.backend.DesktopTlsCheck",
                                              str(dataset), str(tsv)], cwd=root, env=coordinator_env,
                                             capture_output=True, text=True, timeout=35, check=True)
            finally:
                if worker_process.poll() is None:
                    worker_process.terminate()
                    worker_process.wait(timeout=8)

        assert valid.returncode == 0, valid.stdout + valid.stderr
        assert "Transport: mutual TLS" in valid.stdout
        assert "Structured security equivalence: true" in valid.stdout
        assert re.search(r"Heartbeat probes succeeded: [1-9]\d*", valid.stdout)
        assert '"event":"TLS_JOB_COMPLETED"' in valid.stderr
        assert denied.returncode == 1 and "Outcome=TLS_REJECTED" in denied.stdout
        assert '"event":"TLS_JOB_FAILED"' in denied.stderr and "Exception in thread" not in denied.stderr
        assert missing.returncode == 2 and "Invalid coordinator configuration" in missing.stderr
        assert '"event":"TLS_LISTENING"' in console.read_text(encoding="utf-8", errors="replace")

        with args.output.open("x", encoding="utf-8") as output:
            for label, run in (("Authenticated monitored run", valid), ("Certificate identity rejected", denied),
                               ("Missing required configuration rejected", missing)):
                output.write(f"=== {label} (exit {run.returncode}) ===\n")
                output.write((run.stdout + run.stderr).replace(str(directory), "<temporary-directory>"))
            if desktop is not None:
                output.write("=== Authenticated desktop child ===\n")
                output.write(desktop.stdout)
    print("DISTRIBUTED TLS VALIDATION PASS")


if __name__ == "__main__":
    main()
