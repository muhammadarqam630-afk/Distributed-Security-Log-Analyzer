from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
import zipfile

from package import package, sha256
from verify import verified_payload


class ReleaseArchiveTest(unittest.TestCase):
    def setUp(self):
        self.temporary = TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.jar = self.root / "fixture.jar"
        self.revision = "1" * 40
        with zipfile.ZipFile(self.jar, "x") as fixture:
            fixture.writestr("META-INF/MANIFEST.MF",
                             "Manifest-Version: 1.0\r\nMain-Class: com.dsla.app.Main\r\n"
                             "Implementation-Version: fixture\r\n\r\n")

    def test_archives_are_reproducible_and_verify(self):
        left = self.root / "left.zip"
        right = self.root / "right.zip"
        for output in (left, right):
            package(self.jar, output, self.revision)
        self.assertEqual(left.read_bytes(), right.read_bytes())
        manifest, payload = verified_payload(left)
        self.assertEqual(self.revision, manifest["revision"])
        self.assertEqual(self.jar.read_bytes(), payload["dsla.jar"])

    def test_verification_rejects_a_payload_with_a_mismatched_manifest(self):
        original = self.root / "original.zip"
        modified = self.root / "modified.zip"
        package(self.jar, original, self.revision)
        with zipfile.ZipFile(original) as source, zipfile.ZipFile(modified, "x") as destination:
            for name in source.namelist():
                destination.writestr(name, b"different" if name == "QUICKSTART.txt" else source.read(name))
        modified.with_suffix(".zip.sha256").write_text(
            f"{sha256(modified.read_bytes())}  {modified.name}\n", encoding="ascii")
        with self.assertRaisesRegex(ValueError, "Integrity check failed"):
            verified_payload(modified)


if __name__ == "__main__":
    unittest.main()
