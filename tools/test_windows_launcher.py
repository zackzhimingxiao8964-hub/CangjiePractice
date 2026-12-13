import os
from pathlib import Path
import shutil
import stat
import struct
import tempfile
import unittest
import xml.etree.ElementTree as ET

from windows_launcher import ACTIVE_CODE_PAGE, certificate_table, patch_launcher, read_manifests, utf8_manifest


MANIFEST = b'''<?xml version="1.0" encoding="UTF-8"?>
<assembly xmlns="urn:schemas-microsoft-com:asm.v1" manifestVersion="1.0"
 xmlns:asmv3="urn:schemas-microsoft-com:asm.v3">
 <!-- Preserve publisher settings and comments. -->
 <assemblyIdentity name="test" version="1.16.0.0" type="win32"/>
 <asmv3:trustInfo><asmv3:security><asmv3:requestedPrivileges>
  <asmv3:requestedExecutionLevel level="asInvoker" uiAccess="false"/>
 </asmv3:requestedPrivileges></asmv3:security></asmv3:trustInfo>
 <asmv3:application><asmv3:windowsSettings>
  <dpiAwareness xmlns="http://schemas.microsoft.com/SMI/2016/WindowsSettings">PerMonitorV2</dpiAwareness>
 </asmv3:windowsSettings></asmv3:application>
 <compatibility xmlns="urn:schemas-microsoft-com:compatibility.v1">
  <application><supportedOS Id="{8e0f7a12-bfb3-4fe8-b9a5-48fd50a15a9a}"/></application>
 </compatibility>
</assembly>'''


def signature(data):
    root = ET.fromstring(data, parser=ET.XMLParser(target=ET.TreeBuilder(insert_comments=True)))

    def visit(node):
        return (node.tag, sorted(node.attrib.items()), (node.text or "").strip(),
                [visit(child) for child in node if child.tag != ACTIVE_CODE_PAGE])
    return visit(root)


class ManifestTests(unittest.TestCase):
    def test_add_preserves_dpi_execution_level_compatibility_comments_and_identity(self):
        result = utf8_manifest(MANIFEST)
        self.assertEqual(signature(MANIFEST), signature(result))
        settings = ET.fromstring(result).findall(f".//{ACTIVE_CODE_PAGE}")
        self.assertEqual(["UTF-8"], [node.text for node in settings])
        self.assertEqual(result, utf8_manifest(result))

    def test_updates_existing_code_page_without_creating_a_duplicate(self):
        legacy = utf8_manifest(MANIFEST).replace(b">UTF-8<", b">Legacy<")
        result = utf8_manifest(legacy)
        self.assertEqual(signature(legacy), signature(result))
        self.assertEqual(1, len(ET.fromstring(result).findall(f".//{ACTIVE_CODE_PAGE}")))
        self.assertEqual("UTF-8", ET.fromstring(result).find(f".//{ACTIVE_CODE_PAGE}").text)

    def test_ambiguous_or_incorrectly_namespaced_settings_are_rejected(self):
        invalid = MANIFEST.replace(b"</asmv3:windowsSettings>",
                                   b"<activeCodePage>Legacy</activeCodePage></asmv3:windowsSettings>")
        with self.assertRaisesRegex(ValueError, "Ambiguous activeCodePage"):
            utf8_manifest(invalid)
        duplicate = utf8_manifest(MANIFEST).replace(b"</asmv3:windowsSettings>",
            b"<ws2019:activeCodePage>UTF-8</ws2019:activeCodePage></asmv3:windowsSettings>")
        with self.assertRaisesRegex(ValueError, "Ambiguous activeCodePage"):
            utf8_manifest(duplicate)

    def test_refuses_embedded_authenticode_before_resource_mutation(self):
        dos = bytearray(64)
        dos[:2] = b"MZ"
        struct.pack_into("<I", dos, 60, 64)
        coff = bytearray(24)
        coff[:4] = b"PE\0\0"
        struct.pack_into("<H", coff, 20, 240)
        optional = bytearray(240)
        struct.pack_into("<H", optional, 0, 0x20B)
        struct.pack_into("<I", optional, 108, 16)
        struct.pack_into("<II", optional, 144, 1024, 128)
        with tempfile.TemporaryDirectory() as directory:
            executable = Path(directory, "signed.exe")
            executable.write_bytes(dos + coff + optional)
            before = executable.read_bytes()
            self.assertEqual((1024, 128), certificate_table(executable))
            with self.assertRaisesRegex(ValueError, "Authenticode"):
                patch_launcher(executable)
            self.assertEqual(before, executable.read_bytes())

    @unittest.skipUnless(os.name == "nt" and os.environ.get("WINDOWS_NO_MANIFEST_FIXTURE"),
                         "Set WINDOWS_NO_MANIFEST_FIXTURE to a JDK 27 jpackage image")
    def test_jdk27_missing_manifest_uses_explicit_project_file(self):
        source = Path(os.environ["WINDOWS_NO_MANIFEST_FIXTURE"])
        manifest = Path(__file__).resolve().parents[1] / "desktop/src/windows/launcher.manifest"
        with tempfile.TemporaryDirectory() as directory:
            launcher = Path(directory, "倉頡練習.exe")
            shutil.copyfile(source, launcher)
            with self.assertRaises(OSError) as missing:
                patch_launcher(launcher)
            self.assertEqual(missing.exception.winerror, 1813)
            result = patch_launcher(launcher, manifest_if_missing=manifest)
            self.assertTrue(result["manifest_created"])
            self.assertEqual(read_manifests(launcher), {0: manifest.read_bytes()})
            self.assertFalse(patch_launcher(launcher, manifest_if_missing=manifest)["changed"])
            root = ET.fromstring(manifest.read_bytes())
            self.assertEqual("UTF-8", root.find(".//" + ACTIVE_CODE_PAGE).text)
            self.assertEqual("asInvoker", root.find(".//{*}requestedExecutionLevel").get("level"))
            self.assertIn("PerMonitorV2", root.find(".//{*}dpiAwareness").text)

    @unittest.skipUnless(os.name == "nt" and os.environ.get("WINDOWS_LAUNCHER_FIXTURE"),
                         "Set WINDOWS_LAUNCHER_FIXTURE to an unsigned jpackage launcher")
    def test_real_pe_readonly_replacement_preserves_manifest_and_is_idempotent(self):
        fixture = Path(os.environ["WINDOWS_LAUNCHER_FIXTURE"])
        with tempfile.TemporaryDirectory() as directory:
            executable = Path(directory, "測試路徑.exe")
            shutil.copyfile(fixture, executable)
            executable.chmod(stat.S_IREAD)
            try:
                original = read_manifests(executable)
                report = patch_launcher(executable)
                self.assertTrue(report["changed"])
                updated = read_manifests(executable)
                self.assertEqual(set(original), set(updated))
                for language in original:
                    self.assertEqual(signature(original[language]), signature(updated[language]))
                self.assertFalse(executable.stat().st_mode & stat.S_IWRITE)
                again = patch_launcher(executable)
                self.assertFalse(again["changed"])
                self.assertEqual(report["sha256_after"], again["sha256_after"])
            finally:
                executable.chmod(stat.S_IWRITE)


if __name__ == "__main__":
    unittest.main()
