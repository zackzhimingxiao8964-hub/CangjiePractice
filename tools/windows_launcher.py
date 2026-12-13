#!/usr/bin/env python3
"""Enable process-local UTF-8 in an unsigned jpackage Windows launcher.

Preserves the existing RT_MANIFEST/#1 settings and all other PE resources.
Run after jpackage and before Authenticode signing or installer creation.
Windows 10 1903+ supports this process-local manifest option; system locale is
never read or changed. See:
https://learn.microsoft.com/en-us/windows/apps/design/globalizing/use-utf8-code-page
"""

from __future__ import annotations

import argparse
import ctypes
import hashlib
import io
import json
import os
from pathlib import Path
import shutil
import stat
import struct
import tempfile
import xml.etree.ElementTree as ET

ASM1 = "urn:schemas-microsoft-com:asm.v1"
ASM3 = "urn:schemas-microsoft-com:asm.v3"
UTF8_SETTINGS = "http://schemas.microsoft.com/SMI/2019/WindowsSettings"
ACTIVE_CODE_PAGE = f"{{{UTF8_SETTINGS}}}activeCodePage"
RT_MANIFEST = 24
MANIFEST_ID = 1


def certificate_table(path: Path) -> tuple[int, int]:
    """Return PE security-directory offset/size; reject non-PE or truncated input.

    A nonempty table is refused even if its signature is invalid. Catalog
    signatures are external to the file and are not inferred by this check.
    """
    with path.open("rb") as stream:
        dos = stream.read(64)
        if len(dos) != 64 or dos[:2] != b"MZ":
            raise ValueError("Not a Windows PE executable")
        pe_offset = struct.unpack_from("<I", dos, 60)[0]
        stream.seek(pe_offset)
        coff = stream.read(24)
        if len(coff) != 24 or coff[:4] != b"PE\0\0":
            raise ValueError("Missing Windows PE header")
        optional_size = struct.unpack_from("<H", coff, 20)[0]
        optional = stream.read(optional_size)
        if len(optional) != optional_size or len(optional) < 2:
            raise ValueError("Truncated PE optional header")
        magic = struct.unpack_from("<H", optional)[0]
        directory = {0x10B: 96, 0x20B: 112}.get(magic)
        if directory is None or len(optional) < directory:
            raise ValueError("Unsupported PE optional header")
        directory_count = struct.unpack_from("<I", optional, directory - 4)[0]
        if directory_count < 5:
            return 0, 0
        if len(optional) < directory + 40:
            raise ValueError("Truncated PE certificate directory")
        return struct.unpack_from("<II", optional, directory + 32)


def utf8_manifest(original: bytes) -> bytes:
    """Preserve XML settings/attributes/comments, adding or updating code page.

    Already-correct input is returned byte-for-byte for idempotence. Duplicated
    or incorrectly namespaced settings are rejected instead of guessed at.
    """
    # Keep the original namespace prefixes where possible. ElementTree's parser
    # handles the XML declaration/BOM and preserves comments with this builder.
    namespaces = list(ET.iterparse(io.BytesIO(original), events=("start-ns",)))
    for _, (prefix, namespace) in namespaces:
        if not prefix.startswith("ns") or not prefix[2:].isdigit():
            ET.register_namespace(prefix, namespace)
    ET.register_namespace("", ASM1)
    ET.register_namespace("asmv3", ASM3)
    ET.register_namespace("ws2019", UTF8_SETTINGS)
    parser = ET.XMLParser(target=ET.TreeBuilder(insert_comments=True))
    root = ET.fromstring(original, parser=parser)
    if root.tag != f"{{{ASM1}}}assembly":
        raise ValueError("Expected a Win32 assembly manifest")
    active = [node for node in root.iter() if isinstance(node.tag, str)
              and node.tag.rsplit("}", 1)[-1] == "activeCodePage"]
    if len(active) > 1 or any(node.tag != ACTIVE_CODE_PAGE for node in active):
        raise ValueError("Ambiguous activeCodePage manifest setting")
    if active:
        if active[0].text == "UTF-8":
            return original
        active[0].text = "UTF-8"
    else:
        applications = [node for node in root if node.tag in
                        (f"{{{ASM1}}}application", f"{{{ASM3}}}application")]
        if len(applications) > 1:
            raise ValueError("Ambiguous application manifest settings")
        application = applications[0] if applications else ET.SubElement(root, f"{{{ASM3}}}application")
        windows = [node for node in application if node.tag in
                   (f"{{{ASM1}}}windowsSettings", f"{{{ASM3}}}windowsSettings")]
        if len(windows) > 1:
            raise ValueError("Ambiguous windowsSettings manifest element")
        settings = windows[0] if windows else ET.SubElement(application, f"{{{ASM3}}}windowsSettings")
        ET.SubElement(settings, ACTIVE_CODE_PAGE).text = "UTF-8"
    return ET.tostring(root, encoding="utf-8", xml_declaration=True)


def _kernel32():
    if os.name != "nt":
        raise OSError("Windows resource updates require Windows")
    from ctypes import wintypes
    kernel = ctypes.WinDLL("kernel32", use_last_error=True)
    kernel.LoadLibraryExW.argtypes = [wintypes.LPCWSTR, wintypes.HANDLE, wintypes.DWORD]
    kernel.LoadLibraryExW.restype = wintypes.HMODULE
    kernel.FreeLibrary.argtypes = [wintypes.HMODULE]
    kernel.FreeLibrary.restype = wintypes.BOOL
    kernel.FindResourceExW.argtypes = [wintypes.HMODULE, ctypes.c_void_p, ctypes.c_void_p, wintypes.WORD]
    kernel.FindResourceExW.restype = ctypes.c_void_p
    kernel.LoadResource.argtypes = [wintypes.HMODULE, ctypes.c_void_p]
    kernel.LoadResource.restype = ctypes.c_void_p
    kernel.LockResource.argtypes = [ctypes.c_void_p]
    kernel.LockResource.restype = ctypes.c_void_p
    kernel.SizeofResource.argtypes = [wintypes.HMODULE, ctypes.c_void_p]
    kernel.SizeofResource.restype = wintypes.DWORD
    kernel.BeginUpdateResourceW.argtypes = [wintypes.LPCWSTR, wintypes.BOOL]
    kernel.BeginUpdateResourceW.restype = wintypes.HANDLE
    kernel.UpdateResourceW.argtypes = [wintypes.HANDLE, ctypes.c_void_p, ctypes.c_void_p,
                                      wintypes.WORD, ctypes.c_void_p, wintypes.DWORD]
    kernel.UpdateResourceW.restype = wintypes.BOOL
    kernel.EndUpdateResourceW.argtypes = [wintypes.HANDLE, wintypes.BOOL]
    kernel.EndUpdateResourceW.restype = wintypes.BOOL
    return kernel


def read_manifests(path: Path) -> dict[int, bytes]:
    """Read each language of RT_MANIFEST/#1 without executing the binary."""
    from ctypes import wintypes
    kernel = _kernel32()
    # DATAFILE | IMAGE_RESOURCE: resource inspection only, no entry point/DllMain.
    module = kernel.LoadLibraryExW(str(path.resolve()), None, 0x02 | 0x20)
    if not module:
        raise ctypes.WinError(ctypes.get_last_error())
    try:
        languages: list[int] = []
        callback_type = ctypes.WINFUNCTYPE(wintypes.BOOL, wintypes.HMODULE,
                                          ctypes.c_void_p, ctypes.c_void_p,
                                          wintypes.WORD, ctypes.c_ssize_t)

        @callback_type
        def collect_language(_module, _type, _name, language, _parameter):
            languages.append(int(language))
            return True

        kernel.EnumResourceLanguagesW.argtypes = [wintypes.HMODULE, ctypes.c_void_p,
                                                  ctypes.c_void_p, callback_type,
                                                  ctypes.c_ssize_t]
        kernel.EnumResourceLanguagesW.restype = wintypes.BOOL
        if not kernel.EnumResourceLanguagesW(module, RT_MANIFEST, MANIFEST_ID, collect_language, 0):
            raise ctypes.WinError(ctypes.get_last_error())
        result = {}
        for language in languages:
            resource = kernel.FindResourceExW(module, RT_MANIFEST, MANIFEST_ID, language)
            if not resource:
                raise ctypes.WinError(ctypes.get_last_error())
            size = kernel.SizeofResource(module, resource)
            if not 0 < size <= 1024 * 1024:
                raise ValueError("Invalid or oversized launcher manifest")
            loaded = kernel.LoadResource(module, resource)
            pointer = kernel.LockResource(loaded) if loaded else None
            if not pointer:
                raise ctypes.WinError(ctypes.get_last_error())
            result[language] = ctypes.string_at(pointer, size)
        if not result:
            raise ValueError("Launcher has no RT_MANIFEST/#1 resource")
        return result
    finally:
        kernel.FreeLibrary(module)


def patch_launcher(path: Path, backup: Path | None = None,
                   manifest_if_missing: Path | None = None) -> dict:
    if path.is_symlink():
        raise ValueError("Refusing to replace a symlink")
    path = path.resolve(strict=True)
    if path.suffix.lower() != ".exe" or not path.is_file():
        raise ValueError("Expected an existing .exe launcher")
    if any(certificate_table(path)):
        raise ValueError("Refusing a PE with an embedded Authenticode certificate; patch before signing")
    before = hashlib.sha256(path.read_bytes()).hexdigest()
    try:
        original = read_manifests(path)
    except OSError as exc:
        # The Temurin 27 jpackage launcher omits RT_MANIFEST. Only supply our
        # application manifest when the resource type is entirely absent.
        if getattr(exc, "winerror", None) != 1813 or manifest_if_missing is None:
            raise
        original = {}
    if original:
        updated = {language: utf8_manifest(data) for language, data in original.items()}
    else:
        updated = {0: utf8_manifest(manifest_if_missing.read_bytes())}
    changed = original != updated
    if changed:
        if backup is not None:
            backup = backup.resolve()
            if backup == path or backup.exists():
                raise ValueError("Backup must be a new path distinct from the launcher")
            backup.parent.mkdir(parents=True, exist_ok=True)
            with backup.open("xb") as output, path.open("rb") as source:
                shutil.copyfileobj(source, output)
        temporary = None
        try:
            with tempfile.NamedTemporaryFile(prefix=f".{path.stem}-", suffix=".exe",
                                             dir=path.parent, delete=False) as stream:
                temporary = Path(stream.name)
            # jpackage marks launchers read-only. Keep the temporary copy writable
            # without changing source attributes until the verified replacement.
            shutil.copyfile(path, temporary)
            if any(certificate_table(temporary)):
                raise ValueError("Refusing a signed temporary PE")
            kernel = _kernel32()
            handle = kernel.BeginUpdateResourceW(str(temporary), False)
            if not handle:
                raise ctypes.WinError(ctypes.get_last_error())
            try:
                for language, data in updated.items():
                    buffer = ctypes.create_string_buffer(data)
                    if not kernel.UpdateResourceW(handle, RT_MANIFEST, MANIFEST_ID,
                                                  language, buffer, len(data)):
                        raise ctypes.WinError(ctypes.get_last_error())
                update_handle, handle = handle, None
                if not kernel.EndUpdateResourceW(update_handle, False):
                    raise ctypes.WinError(ctypes.get_last_error())
            finally:
                if handle:
                    kernel.EndUpdateResourceW(handle, True)
            if read_manifests(temporary) != updated:
                raise ValueError("Updated manifest verification failed")
            if hashlib.sha256(path.read_bytes()).hexdigest() != before:
                raise ValueError("Launcher changed during patching; refusing replacement")
            original_mode = path.stat().st_mode
            if not original_mode & stat.S_IWRITE:
                path.chmod(original_mode | stat.S_IWRITE)
            try:
                os.replace(temporary, path)
                temporary = None
            finally:
                path.chmod(original_mode)
        finally:
            if temporary is not None:
                temporary.unlink(missing_ok=True)
    return {"launcher": str(path), "changed": changed,
            "manifest_created": not original, "manifest_languages": sorted(updated), "active_code_page": "UTF-8",
            "sha256_before": before, "sha256_after": hashlib.sha256(path.read_bytes()).hexdigest(),
            "system_locale_changed": False,
            "minimum_windows_for_process_utf8": "Windows 10 version 1903"}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("launcher", type=Path)
    parser.add_argument("--backup", type=Path, help="Optional new path for an unmodified original")
    parser.add_argument("--manifest-if-missing", type=Path,
                        help="Application manifest for a jpackage image with no RT_MANIFEST")
    parser.add_argument("--inspect", action="store_true", help="Read embedded manifest without modification")
    args = parser.parse_args()
    if args.inspect:
        print(json.dumps({str(language): data.decode("utf-8-sig")
                          for language, data in read_manifests(args.launcher).items()}, indent=2))
    else:
        print(json.dumps(patch_launcher(args.launcher, args.backup, args.manifest_if_missing), indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
