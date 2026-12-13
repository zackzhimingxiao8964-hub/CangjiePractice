#!/usr/bin/env python3
"""Build a Linux x64 JVM distribution and a Debian package on any build host.

The input jars must come from :desktop:exportLinuxRuntime. A separately verified
Temurin Linux JRE is copied directly between tar streams, preserving executable
bits and links without extracting Linux binaries onto the build host.
"""

from __future__ import annotations

import argparse
import copy
import gzip
import hashlib
import io
import json
import posixpath
import re
import shutil
import tarfile
import tempfile
import zipfile
from pathlib import Path, PurePosixPath


ROOT = Path(__file__).resolve().parents[1]
RUNTIME = json.loads((ROOT / "docs/runtime-source.json").read_text(encoding="utf-8-sig"))
JAVA_VERSION = RUNTIME["java_version"]
JAVA_MAJOR = int(JAVA_VERSION.split(".")[0])
APP = "cangjie-practice"
MAIN = "com/cangjie/practice/desktop/MainKt.class"
EPOCH = 0


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as source:
        for block in iter(lambda: source.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def safe_name(raw: str) -> PurePosixPath:
    """Reject paths whose meaning changes when an archive is extracted."""
    name = PurePosixPath(raw)
    if (not raw or raw.startswith("/") or "\\" in raw or "\x00" in raw
            or any(part in ("", "..", ".") for part in raw.rstrip("/").split("/"))
            or not name.parts or ":" in name.parts[0]):
        raise ValueError(f"Unsafe archive path: {raw!r}")
    return name


def elf_x64(data: bytes, label: str) -> None:
    if len(data) < 20 or data[:6] != b"\x7fELF\x02\x01" or int.from_bytes(data[18:20], "little") != 62:
        raise ValueError(f"{label} is not a Linux ELF x86-64 binary")


def canonical(info: tarfile.TarInfo, name: str) -> tarfile.TarInfo:
    result = copy.copy(info)
    result.name = name
    result.uid = result.gid = 0
    result.uname = result.gname = "root"
    result.mtime = EPOCH
    result.mode &= 0o777  # never carry setuid/setgid from an input archive
    result.pax_headers = {}
    return result


class PackageTarFile(tarfile.TarFile):
    """Write explicit directories before their children, as required by dpkg."""

    def __init__(self, *args, **kwargs):
        self._entries: dict[str, bool] = {}
        super().__init__(*args, **kwargs)

    def addfile(self, tarinfo: tarfile.TarInfo, fileobj=None) -> None:
        path = safe_name(tarinfo.name)
        for directory in reversed(path.parents):
            if not directory.parts:
                continue
            key = str(directory)
            if key in self._entries:
                if not self._entries[key]:
                    raise ValueError(f"Non-directory parent: {key}")
                continue
            parent = tarfile.TarInfo(key)
            parent.type = tarfile.DIRTYPE
            parent.mode = 0o755
            super().addfile(canonical(parent, key))
            self._entries[key] = True
        key = str(path)
        if key in self._entries:
            if self._entries[key] and tarinfo.isdir():
                return
            raise ValueError(f"Duplicate package entry: {key}")
        super().addfile(tarinfo, fileobj)
        self._entries[key] = tarinfo.isdir()


def add_bytes(archive: tarfile.TarFile, name: str, data: bytes, mode: int = 0o644) -> None:
    safe_name(name)
    info = tarfile.TarInfo(name)
    info.size = len(data)
    info.mode = mode
    archive.addfile(canonical(info, name), io.BytesIO(data))


def add_file(archive: tarfile.TarFile, name: str, path: Path) -> None:
    if not path.is_file() or path.is_symlink():
        raise ValueError(f"Expected an ordinary input file: {path}")
    info = tarfile.TarInfo(str(safe_name(name)))
    info.size = path.stat().st_size
    info.mode = 0o644
    with path.open("rb") as data:
        archive.addfile(canonical(info, name), data)


def add_link(archive: tarfile.TarFile, name: str, target: str) -> None:
    safe_name(name)
    info = tarfile.TarInfo(name)
    info.type = tarfile.SYMTYPE
    info.linkname = target
    info.mode = 0o777
    archive.addfile(canonical(info, name))


def validate_jars(jars: Path) -> dict:
    files = sorted(jars.glob("*.jar"))
    if not files:
        raise ValueError(f"No jars found at {jars}; run :desktop:exportLinuxRuntime first")
    found = {"main_class": False, "dictionary": False, "skiko_linux_x64": False, "sqlite_linux_x64": False}
    records = []
    for path in files:
        if "skiko-awt-runtime-" in path.name and "linux-x64" not in path.name:
            raise ValueError(f"Wrong platform graphics runtime: {path.name}")
        with zipfile.ZipFile(path) as archive:
            names = set(archive.namelist())
            if MAIN in names:
                data = archive.read(MAIN)
                if len(data) < 8 or data[:4] != b"\xca\xfe\xba\xbe":
                    raise ValueError("Application entry point is not a JVM class")
                if int.from_bytes(data[6:8], "big") > JAVA_MAJOR + 44:
                    raise ValueError(f"Application bytecode requires a newer runtime than Java {JAVA_MAJOR}")
                found["main_class"] = True
            if "cangjie.dbz" in names:
                found["dictionary"] = True
            for name in names:
                if name.endswith("libskiko-linux-x64.so"):
                    elf_x64(archive.read(name)[:64], f"{path.name}:{name}")
                    found["skiko_linux_x64"] = True
                if name == "natives/linux_x64/libsqliteJni.so":
                    elf_x64(archive.read(name)[:64], f"{path.name}:{name}")
                    found["sqlite_linux_x64"] = True
        records.append({"name": path.name, "size": path.stat().st_size, "sha256": sha256(path)})
    missing = [name for name, passed in found.items() if not passed]
    if missing:
        raise ValueError(f"Incomplete Linux runtime jars: {', '.join(missing)}")
    return {"checks": found, "jars": records}


def validate_jre(archive: tarfile.TarFile) -> tuple[str, dict]:
    members = archive.getmembers()
    normalized_names = [str(safe_name(member.name)) for member in members]
    if len(set(normalized_names)) != len(normalized_names):
        raise ValueError("JRE archive contains duplicate members")
    roots = {safe_name(member.name).parts[0] for member in members}
    if len(roots) != 1:
        raise ValueError("JRE archive must contain exactly one top-level directory")
    root = roots.pop()
    by_name = {member.name.rstrip("/"): member for member in members}
    java = by_name.get(f"{root}/bin/java")
    release = by_name.get(f"{root}/release")
    if java is None or not java.isfile() or release is None or not release.isfile():
        raise ValueError("JRE archive is missing bin/java or release metadata")
    if not java.mode & 0o111:
        raise ValueError("JRE bin/java is not executable")
    with archive.extractfile(java) as source:
        elf_x64(source.read(64), "JRE bin/java")
    with archive.extractfile(release) as source:
        text = source.read(64 * 1024).decode("utf-8", errors="strict")
    values = dict(re.findall(r'^([A-Z_]+)="([^"\n]*)"$', text, flags=re.MULTILINE))
    if values.get("OS_NAME") != "Linux" or values.get("OS_ARCH") not in ("x86_64", "amd64"):
        raise ValueError("JRE release metadata does not identify Linux x86-64")
    if values.get("JAVA_VERSION") != JAVA_VERSION:
        raise ValueError(f"Java {JAVA_VERSION} is required by this release profile")
    if "Eclipse Adoptium" not in values.get("IMPLEMENTOR", ""):
        raise ValueError("This release profile requires the verified Eclipse Adoptium runtime")
    # Validate all links before any release archive is written.
    for member in members:
        if member.issym():
            if member.linkname.startswith("/") or "\\" in member.linkname:
                raise ValueError(f"Unsafe JRE symlink: {member.name}")
            target = posixpath.normpath(posixpath.join(posixpath.dirname(member.name), member.linkname))
            if target != root and not target.startswith(root + "/"):
                raise ValueError(f"JRE symlink escapes its runtime: {member.name}")
        elif member.islnk():
            target = str(safe_name(member.linkname))
            if target != root and not target.startswith(root + "/"):
                raise ValueError(f"JRE hardlink escapes its runtime: {member.name}")
        elif not (member.isfile() or member.isdir()):
            raise ValueError(f"Unsupported JRE archive member: {member.name}")
    return root, values


def copy_jre(destination: tarfile.TarFile, source: tarfile.TarFile, root: str, prefix: str) -> None:
    for member in sorted(source.getmembers(), key=lambda entry: entry.name):
        relative = PurePosixPath(member.name).relative_to(root)
        name = f"{prefix}/lib/runtime" + (f"/{relative}" if str(relative) != "." else "")
        info = canonical(member, name)
        if member.islnk():
            target = PurePosixPath(member.linkname).relative_to(root)
            info.linkname = f"{prefix}/lib/runtime/{target}"
        if member.isfile():
            with source.extractfile(member) as data:
                destination.addfile(info, data)
        else:
            destination.addfile(info)


LAUNCHER = b'''#!/bin/sh
set -eu
script=$(readlink -f -- "$0")
app_dir=$(CDPATH= cd -- "$(dirname -- "$script")/.." && pwd -P)
exec "$app_dir/lib/runtime/bin/java" \\
  --enable-native-access=ALL-UNNAMED -XX:+UseCompactObjectHeaders \\
  -Dfile.encoding=UTF-8 -Dcompose.application.configure.swing.globals=true \\
  -cp "$app_dir/lib/app/*" com.cangjie.practice.desktop.MainKt "$@"
'''


def desktop_entry(installed: bool) -> bytes:
    command = "/opt/cangjie-practice/bin/cangjie-practice" if installed else "cangjie-practice"
    icon = "/opt/cangjie-practice/share/icon.png" if installed else "cangjie-practice"
    return (f"[Desktop Entry]\nType=Application\nName=Cangjie Practice\nName[zh_HK]=倉頡練習\n"
            f"Comment=Offline Cangjie typing practice\nExec={command}\nIcon={icon}\n"
            "Terminal=false\nCategories=Education;\nStartupWMClass=com-cangjie-practice-desktop-MainKt\n").encode("utf-8")


def add_support_files(archive: tarfile.TarFile, prefix: str, root: Path, version: str) -> None:
    add_file(archive, f"{prefix}/share/icon.png", root / "desktop/icons/icon.png")
    for directory in ("app/src/main/assets/licenses", "third_party/data/cjkvi-ids", "third_party/data/cangjie",
                      "third_party/data/radicals"):
        source = root / directory
        if not source.is_dir():
            raise ValueError(f"Required notices/source directory is absent: {source}")
        base = "licenses" if directory.endswith("licenses") else f"sources/{directory}"
        for path in sorted(source.rglob("*")):
            if path.is_file():
                add_file(archive, f"{prefix}/share/{base}/{path.relative_to(source).as_posix()}", path)
    for name in ("AuxGlyphs.kt", "CangjieRadicals.kt", "RegionalFrequency.kt", "RegionalForms.kt",
                 "RegionalFormIndex.kt", "PracticeOptions.kt"):
        relative = f"shared/src/jvmCommonMain/kotlin/com/cangjie/practice/data/{name}"
        add_file(archive, f"{prefix}/share/sources/{relative}", root / relative)
    for name in ("blocks.py", "bopomofo.py", "build_db.py", "build_split.py", "commercial_data.py",
                 "fetch_sources.sh", "lexicon.py", "meanings.py", "readings.py",
                 "code_tables.py", "cangjie_aliases.py", "audit_dictionary.py",
                 "rebuild_dictionary.py", "patch_meanings.py", "patch_lexicon.py",
                 "requirements-dictionary.txt", "verify_readings.py", "compare_dictionaries.py",
                 "audit_radicals.py", "audit_fonts.py", "requirements-font-audit.txt",
                 "regional_forms.py", "regional_frequency.py"):
        add_file(archive, f"{prefix}/share/sources/tools/{name}", root / "tools" / name)
    for name in ("COMMERCIAL-READINESS.md", "commercial-data-audit.json", "DICTIONARY.md", "dictionary-rebuild.json",
                 f"radicals-{version}.json", f"font-audit-{version}.json", "REGIONAL-FORMS.md", "REGIONAL-FREQUENCY.md"):
        add_file(archive, f"{prefix}/share/docs/{name}", root / "docs" / name)


def add_application(archive: tarfile.TarFile, prefix: str, jars: Path, root: Path,
                    jre: tarfile.TarFile, jre_root: str, metadata: dict) -> None:
    copy_jre(archive, jre, jre_root, prefix)
    for path in sorted(jars.glob("*.jar")):
        add_file(archive, f"{prefix}/lib/app/{path.name}", path)
    add_bytes(archive, f"{prefix}/bin/cangjie-practice", LAUNCHER, 0o755)
    add_bytes(archive, f"{prefix}/share/cangjie-practice.desktop", desktop_entry(False))
    add_bytes(archive, f"{prefix}/share/build-info.json", (json.dumps(metadata, indent=2) + "\n").encode())
    add_bytes(archive, f"{prefix}/README.txt", (
        "Cangjie Practice — Linux x64\n\n"
        "Portable: extract this archive, then run ./bin/cangjie-practice.\n"
        "The Java runtime is bundled. Run ./bin/cangjie-practice --self-test for an offline check.\n"
        "Requires a glibc-based Linux desktop with X11/Wayland via XWayland, "
        "fontconfig, FreeType and the standard X11 libraries.\n"
        "Learning data remain in $XDG_DATA_HOME/cangjie-practice or "
        "~/.local/share/cangjie-practice.\n\n"
        "This package was assembled on another platform. See the matching source "
        "archive (docs/RELEASE-" + metadata["version"] + ".md) for platform test results.\n"
        "Commercial licensing review remains outstanding; read "
        "share/docs/COMMERCIAL-READINESS.md and share/licenses/.\n"
    ).encode("utf-8"))
    add_support_files(archive, prefix, root, metadata["version"])


def write_gzip_tar(path: Path, writer) -> None:
    with path.open("wb") as target:
        with gzip.GzipFile(filename="", mode="wb", fileobj=target, mtime=EPOCH, compresslevel=6) as compressed:
            with PackageTarFile.open(mode="w|", fileobj=compressed, format=tarfile.GNU_FORMAT) as archive:
                writer(archive)


def write_ar(path: Path, members: list[tuple[str, Path | bytes]]) -> None:
    with path.open("wb") as target:
        target.write(b"!<arch>\n")
        for name, content in members:
            size = len(content) if isinstance(content, bytes) else content.stat().st_size
            header = f"{name + '/':<16}{0:<12}{0:<6}{0:<6}{'100644':<8}{size:<10}`\n".encode("ascii")
            if len(header) != 60:
                raise ValueError("Invalid Debian ar member header")
            target.write(header)
            if isinstance(content, bytes):
                target.write(content)
            else:
                with content.open("rb") as source:
                    shutil.copyfileobj(source, target, 1024 * 1024)
            if size % 2:
                target.write(b"\n")


def expected_jre_hash(root: Path, explicit: str | None) -> str:
    value = explicit
    if value is None:
        manifest = root / "docs/runtime-source.json"
        if manifest.is_file():
            raw = json.loads(manifest.read_text(encoding="utf-8-sig"))
            value = raw.get("linux_jre", {}).get("sha256")
    if value is None or not re.fullmatch(r"[0-9a-fA-F]{64}", value):
        raise ValueError("Supply --jre-sha256 from the official JRE package metadata")
    return value.lower()


def build(jars: Path, jre_path: Path, output: Path, version: str,
          expected_hash: str, root: Path = ROOT) -> dict:
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", version):
        raise ValueError("Version must have the form major.minor.patch")
    actual_hash = sha256(jre_path)
    if actual_hash != expected_hash.lower():
        raise ValueError("JRE SHA-256 does not match the expected official download hash")
    checks = validate_jars(jars)
    output.mkdir(parents=True, exist_ok=True)
    with tarfile.open(jre_path, "r:gz") as jre:
        jre_root, release = validate_jre(jre)
        metadata = {"application": "Cangjie Practice", "version": version, "platform": "linux-x64",
                    "packaging": "fresh cross-host archive assembly", "linux_runtime_tested": False,
                    "commercial_clearance": "outstanding; see COMMERCIAL-READINESS.md",
                    "jre": {"sha256": actual_hash, "release": release}, **checks}
        with tempfile.TemporaryDirectory(prefix=".linux-package-", dir=output) as work_name:
            work = Path(work_name)
            portable = work / f"cangjie-practice-{version}-linux-x64.tar.gz"
            write_gzip_tar(portable, lambda archive: add_application(
                archive, APP, jars, root, jre, jre_root, metadata))
            data = work / "data.tar.gz"

            def deb_data(archive):
                add_application(archive, f"opt/{APP}", jars, root, jre, jre_root, metadata)
                add_link(archive, "usr/bin/cangjie-practice", "/opt/cangjie-practice/bin/cangjie-practice")
                add_bytes(archive, "usr/share/applications/cangjie-practice.desktop", desktop_entry(True))
                add_file(archive, "usr/share/icons/hicolor/256x256/apps/cangjie-practice.png",
                         root / "desktop/icons/icon.png")
                add_file(archive, "usr/share/doc/cangjie-practice/copyright",
                         root / "app/src/main/assets/licenses/THIRD-PARTY-NOTICES.txt")

            write_gzip_tar(data, deb_data)
            control = work / "control.tar.gz"
            installed_kib = 0
            checksums = []
            with tarfile.open(data, "r|gz") as data_archive:
                for member in data_archive:
                    installed_kib += max(1, (member.size + 1023) // 1024)
                    if member.isfile():
                        # dpkg --verify uses MD5 for local file damage detection.
                        md5 = hashlib.md5(usedforsecurity=False)
                        with data_archive.extractfile(member) as source:
                            for block in iter(lambda: source.read(1024 * 1024), b""):
                                md5.update(block)
                        checksums.append(f"{md5.hexdigest()}  {member.name}\n")
            control_text = (
                f"Package: cangjie-practice\nVersion: {version}\nSection: education\nPriority: optional\n"
                "Architecture: amd64\nMaintainer: CangjiePractice\n"
                f"Installed-Size: {installed_kib}\n"
                "Depends: libc6 (>= 2.28), libgcc-s1, libstdc++6, zlib1g, libx11-6, libxext6, "
                "libxi6, libxrender1, libxtst6, libfreetype6, libfontconfig1\n"
                "Suggests: fonts-noto-cjk | fonts-wqy-zenhei\n"
                "Description: Offline Cangjie typing practice\n"
                " Supports Cangjie 3 and 5 with a bundled Java runtime.\n"
            ).encode()

            def deb_control(archive):
                add_bytes(archive, "control", control_text)
                add_bytes(archive, "md5sums", "".join(checksums).encode("utf-8"))

            write_gzip_tar(control, deb_control)
            deb = work / f"cangjie-practice_{version}_amd64.deb"
            write_ar(deb, [("debian-binary", b"2.0\n"), ("control.tar.gz", control), ("data.tar.gz", data)])
            artifacts = []
            for file in (portable, deb):
                artifacts.append({"name": file.name, "size": file.stat().st_size, "sha256": sha256(file)})
                file.replace(output / file.name)
            report = {**metadata, "artifacts": artifacts}
            report_path = work / f"linux-package-verification-{version}.json"
            report_path.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
            report_path.replace(output / report_path.name)
    return report


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jars", type=Path, default=ROOT / "desktop/build/release/linux-libs")
    parser.add_argument("--jre", type=Path, default=ROOT / ".tools" / RUNTIME["linux_jre"]["name"])
    parser.add_argument("--jre-sha256")
    parser.add_argument("--output", type=Path, default=ROOT / "dist")
    parser.add_argument("--version", default=None)
    args = parser.parse_args()
    version = args.version
    if version is None:
        source = (ROOT / "gradle.properties").read_text(encoding="utf-8-sig")
        match = re.search(r"^CJ_VERSION=(.*)$", source, flags=re.MULTILINE)
        if match is None:
            parser.error("CJ_VERSION is missing from gradle.properties")
        version = match.group(1).strip()
    try:
        result = build(args.jars, args.jre, args.output, version,
                       expected_jre_hash(ROOT, args.jre_sha256))
    except (OSError, ValueError, KeyError, tarfile.TarError, zipfile.BadZipFile) as error:
        parser.exit(1, f"Packaging failed: {error}\n")
    print(json.dumps({"artifacts": result["artifacts"], "linux_runtime_tested": False}, indent=2))


if __name__ == "__main__":
    main()
