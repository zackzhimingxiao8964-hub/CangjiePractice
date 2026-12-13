"""Packaging boundary regressions: target architecture and safe Linux archives."""

import io
from pathlib import Path
import tarfile
import tempfile
import unittest
import zipfile

import package_linux as package
import verify_release


def elf(machine=62):
    result = bytearray(64)
    result[:6] = b"\x7fELF\x02\x01"
    result[18:20] = machine.to_bytes(2, "little")
    return bytes(result)


class LinuxPackagingTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.root = Path(self.temp.name)
        self.jars = self.root / "jars"
        self.jars.mkdir()
        with zipfile.ZipFile(self.jars / "desktop.jar", "w") as archive:
            archive.writestr(package.MAIN, b"\xca\xfe\xba\xbe\x00\x00\x00\x41")
            archive.writestr("cangjie.dbz", b"fixture")
        with zipfile.ZipFile(self.jars / "skiko-awt-runtime-linux-x64.jar", "w") as archive:
            archive.writestr("libskiko-linux-x64.so", elf())
        with zipfile.ZipFile(self.jars / "sqlite-bundled.jar", "w") as archive:
            archive.writestr("natives/linux_x64/libsqliteJni.so", elf())
        self.jre = self.root / "jre.tar.gz"
        self.write_jre()

    def tearDown(self):
        self.temp.cleanup()

    def write_jre(self, bad_link=False):
        with tarfile.open(self.jre, "w:gz") as archive:
            package.add_bytes(archive, "runtime/bin/java", elf(), 0o755)
            package.add_bytes(archive, "runtime/release", (
                f'JAVA_VERSION="{package.JAVA_VERSION}"\nOS_NAME="Linux"\nOS_ARCH="x86_64"\n'
                'IMPLEMENTOR="Eclipse Adoptium"\n').encode())
            package.add_bytes(archive, "runtime/legal/java.base/LICENSE", b"license")
            package.add_link(archive, "runtime/lib/legal", "../../outside" if bad_link else "../legal")

    def support_files(self):
        files = ["desktop/icons/icon.png", "app/src/main/assets/licenses/THIRD-PARTY-NOTICES.txt",
                 "third_party/data/cangjie/manifest.json", "third_party/data/cjkvi-ids/ids.txt", "docs/COMMERCIAL-READINESS.md",
                 "docs/commercial-data-audit.json", "docs/DICTIONARY.md", "docs/dictionary-rebuild.json",
                 "docs/radicals-1.16.0.json", "docs/font-audit-1.16.0.json",
                 "third_party/data/radicals/manifest.json",
                 "shared/src/jvmCommonMain/kotlin/com/cangjie/practice/data/AuxGlyphs.kt",
                 "shared/src/jvmCommonMain/kotlin/com/cangjie/practice/data/CangjieRadicals.kt"]
        files += ["docs/REGIONAL-FORMS.md", "docs/REGIONAL-FREQUENCY.md"]
        files += [f"shared/src/jvmCommonMain/kotlin/com/cangjie/practice/data/{name}.kt"
                  for name in ("RegionalForms", "RegionalFormIndex", "RegionalFrequency", "PracticeOptions")]
        files += [f"tools/{name}" for name in (
            "regional_forms.py", "regional_frequency.py",
            "blocks.py", "bopomofo.py", "build_db.py", "build_split.py", "commercial_data.py",
            "fetch_sources.sh", "lexicon.py", "meanings.py", "readings.py",
                 "code_tables.py", "cangjie_aliases.py", "audit_dictionary.py",
                 "rebuild_dictionary.py", "patch_meanings.py", "patch_lexicon.py",
                 "requirements-dictionary.txt", "verify_readings.py", "compare_dictionaries.py",
                 "audit_radicals.py", "audit_fonts.py", "requirements-font-audit.txt")]
        for name in files:
            path = self.root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(b"fixture")

    def test_rejects_paths_or_runtime_links_escaping_the_bundle(self):
        for name in ("../escape", "/absolute", "root/../escape", "C:/outside", "root\\escape"):
            with self.subTest(name=name), self.assertRaises(ValueError):
                package.safe_name(name)
        self.write_jre(bad_link=True)
        with tarfile.open(self.jre) as archive, self.assertRaisesRegex(ValueError, "escapes"):
            package.validate_jre(archive)

    def test_rejects_wrong_native_architecture(self):
        with zipfile.ZipFile(self.jars / "skiko-awt-runtime-linux-x64.jar", "w") as archive:
            archive.writestr("libskiko-linux-x64.so", elf(machine=183))
        with self.assertRaisesRegex(ValueError, "ELF x86-64"):
            package.validate_jars(self.jars)

    def test_wrong_download_checksum_cannot_create_a_release(self):
        output = self.root / "output"
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            package.build(self.jars, self.jre, output, "1.16.0", "0" * 64, self.root)
        self.assertFalse(output.exists())

    def test_tar_rejects_duplicates_and_non_directory_parents(self):
        with package.PackageTarFile.open(fileobj=io.BytesIO(), mode="w") as archive:
            package.add_bytes(archive, "opt/example/bin", b"data")
            with self.assertRaisesRegex(ValueError, "Duplicate"):
                package.add_bytes(archive, "opt/example/bin", b"other")
            with self.assertRaisesRegex(ValueError, "Non-directory"):
                package.add_bytes(archive, "opt/example/bin/child", b"bad")

    def test_verifier_rejects_missing_dpkg_parents(self):
        raw = io.BytesIO()
        with tarfile.open(fileobj=raw, mode="w") as archive:
            package.add_bytes(archive, "opt/app/bin/run", b"data")
        raw.seek(0)
        with tarfile.open(fileobj=raw) as archive, self.assertRaisesRegex(ValueError, "parent directory"):
            verify_release.verify_linux_tar(archive, "", "")

    def test_packages_preserve_executables_sources_links_and_are_repeatable(self):
        self.support_files()
        output = self.root / "output"
        expected = package.sha256(self.jre)
        first = package.build(self.jars, self.jre, output, "1.16.0", expected, self.root)
        second = package.build(self.jars, self.jre, output, "1.16.0", expected, self.root)
        self.assertEqual(first["artifacts"], second["artifacts"])
        self.assertFalse(first["linux_runtime_tested"])
        with tarfile.open(output / first["artifacts"][0]["name"]) as archive:
            java = archive.getmember("cangjie-practice/lib/runtime/bin/java")
            self.assertEqual(java.mode, 0o755)
            link = archive.getmember("cangjie-practice/lib/runtime/lib/legal")
            self.assertTrue(link.issym())
            self.assertEqual(link.linkname, "../legal")
            archive.getmember("cangjie-practice/share/sources/third_party/data/cjkvi-ids/ids.txt")
            archive.getmember("cangjie-practice/share/sources/third_party/data/cangjie/manifest.json")
            archive.getmember("cangjie-practice/share/docs/REGIONAL-FREQUENCY.md")
            archive.getmember("cangjie-practice/share/sources/tools/regional_forms.py")
            launcher = archive.extractfile("cangjie-practice/bin/cangjie-practice").read()
            self.assertIn(b'readlink -f -- "$0"', launcher)
        deb = (output / first["artifacts"][1]["name"]).read_bytes()
        self.assertEqual(deb[:8], b"!<arch>\n")
        position = 8
        ar_members = {}
        while position < len(deb):
            header = deb[position:position + 60]
            self.assertEqual(header[58:], b"`\n")
            name = header[:16].decode().strip().rstrip("/")
            size = int(header[48:58])
            ar_members[name] = deb[position + 60:position + 60 + size]
            position += 60 + size + size % 2
        self.assertEqual(ar_members["debian-binary"], b"2.0\n")
        with tarfile.open(fileobj=io.BytesIO(ar_members["control.tar.gz"])) as control:
            sums = control.extractfile("md5sums").read().decode("utf-8").splitlines()
        with tarfile.open(fileobj=io.BytesIO(ar_members["data.tar.gz"])) as archive:
            directories = {"."}
            checksums = []
            for entry in archive:
                self.assertIn(str(package.PurePosixPath(entry.name).parent), directories)
                if entry.isdir():
                    directories.add(entry.name)
                if entry.isfile():
                    content = archive.extractfile(entry).read()
                    md5 = package.hashlib.md5(content, usedforsecurity=False).hexdigest()
                    checksums.append(f"{md5}  {entry.name}")
            self.assertIn("opt/cangjie-practice/lib", directories)
            self.assertEqual(sums, checksums)
            link = archive.getmember("usr/bin/cangjie-practice")
            self.assertEqual(link.linkname, "/opt/cangjie-practice/bin/cangjie-practice")
            desktop = archive.extractfile("usr/share/applications/cangjie-practice.desktop").read()
            self.assertIn(b"Exec=/opt/cangjie-practice/bin/cangjie-practice", desktop)


if __name__ == "__main__":
    unittest.main()
