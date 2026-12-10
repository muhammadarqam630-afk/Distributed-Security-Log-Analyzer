"""Create a deterministic DSLA release archive and SHA-256 sidecar."""

import argparse
import hashlib
import json
from pathlib import Path
import re
import zipfile


FIXED_TIME = (2000, 1, 1, 0, 0, 0)
QUICKSTART = b"""Distributed Security Log Analyzer (DSLA)
Requires Java 17 or later.

  java -jar dsla.jar --help
  java -jar dsla.jar monitor auth-example.csv --threshold 2 --run-seconds 1

MPI and CUDA require the optional runtimes and executables described in the
source repository. The archive contains the Java application and a sample.
"""
SAMPLE = (b"timestamp,ip,username,status\n"
          b"2026-12-10 00:00:00,192.0.2.1,alice,FAILED\n"
          b"2026-12-10 00:00:01,192.0.2.1,alice,FAILED\n")


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def package(jar, output, revision):
    if not re.fullmatch(r"[0-9a-f]{40}", revision):
        raise ValueError("Expected a full Git revision")
    sidecar = output.with_suffix(output.suffix + ".sha256")
    if output.suffix != ".zip" or output.exists() or sidecar.exists():
        raise ValueError("Expected a new ZIP path and checksum")
    with zipfile.ZipFile(jar) as archive:
        contents = archive.read("META-INF/MANIFEST.MF").decode("utf-8")
        if "Main-Class: com.dsla.app.Main" not in contents.splitlines():
            raise ValueError("JAR does not expose the DSLA entry point")
        matches = re.findall(r"^Implementation-Version: ([^\r\n]+)", contents, re.MULTILINE)
        if len(matches) != 1:
            raise ValueError("JAR does not declare a release version")
    members = {"dsla.jar": jar.read_bytes(), "QUICKSTART.txt": QUICKSTART, "auth-example.csv": SAMPLE}
    manifest = {"schema_version": 1, "revision": revision, "version": matches[0],
                "files": {name: {"sha256": sha256(data), "bytes": len(data)}
                          for name, data in members.items()}}
    members["manifest.json"] = (json.dumps(manifest, indent=2, sort_keys=True) + "\n").encode("utf-8")
    with zipfile.ZipFile(output, "x") as archive:
        for name, data in sorted(members.items()):
            info = zipfile.ZipInfo(name, FIXED_TIME)
            info.create_system = 3
            info.external_attr = 0o100644 << 16
            archive.writestr(info, data)
    with sidecar.open("x", encoding="ascii", newline="\n") as stream:
        stream.write(f"{sha256(output.read_bytes())}  {output.name}\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("revision")
    args = parser.parse_args()
    package(args.jar, args.output, args.revision)


if __name__ == "__main__":
    main()
