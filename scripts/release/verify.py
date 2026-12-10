"""Verify the DSLA release checksum, archive layout and member digests."""

import argparse
import json
from pathlib import Path
import re
import zipfile

from package import sha256


PAYLOAD = {"dsla.jar", "QUICKSTART.txt", "auth-example.csv"}
MAX_ARCHIVE_BYTES = 50 * 1024 * 1024


def verified_payload(archive_path):
    checksum_path = archive_path.with_suffix(archive_path.suffix + ".sha256")
    if archive_path.stat().st_size > MAX_ARCHIVE_BYTES or checksum_path.stat().st_size > 512:
        raise ValueError("Release archive or checksum is too large")
    if checksum_path.read_text(encoding="ascii") != f"{sha256(archive_path.read_bytes())}  {archive_path.name}\n":
        raise ValueError("Release checksum mismatch")
    with zipfile.ZipFile(archive_path) as archive:
        entries = archive.infolist()
        required = PAYLOAD | {"manifest.json"}
        if (len(entries) != len(required) or set(archive.namelist()) != required
                or sum(entry.file_size for entry in entries) > MAX_ARCHIVE_BYTES
                or archive.getinfo("manifest.json").file_size > 8192):
            raise ValueError("Unexpected release archive layout")
        manifest = json.loads(archive.read("manifest.json"))
        if (manifest["schema_version"] != 1 or set(manifest["files"]) != PAYLOAD
                or not re.fullmatch(r"[0-9a-f]{40}", manifest["revision"])
                or not manifest["version"]):
            raise ValueError("Invalid release manifest")
        contents = {}
        for name in PAYLOAD:
            data = archive.read(name)
            if manifest["files"][name] != {"sha256": sha256(data), "bytes": len(data)}:
                raise ValueError(f"Integrity check failed for {name}")
            contents[name] = data
    return manifest, contents


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    args = parser.parse_args()
    manifest, _ = verified_payload(args.archive)
    print(f"DSLA_ARCHIVE_PASS version={manifest['version']} revision={manifest['revision']}")


if __name__ == "__main__":
    main()
