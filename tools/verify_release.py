#!/usr/bin/env python3
"""Verify current-version release artifacts and produce checksums/evidence.

This verifier checks package contents, never executes installers, and does not
claim that inspecting an archive is equivalent to a native platform test.
"""

from __future__ import annotations

import argparse
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import re
import struct
import tarfile
import xml.etree.ElementTree as ET
import zipfile


ROOT = Path(__file__).resolve().parents[1]
ASSETS = dict(line.split("=", 1) for line in (ROOT / "gradle/assets.properties").read_text("ascii").splitlines()
              if line and not line.startswith("#"))
EXPECTED_DB = ASSETS["cangjie.dbz"]
RUNTIME = json.loads((ROOT / "docs/runtime-source.json").read_text(encoding="utf-8-sig"))
JAVA_VERSION = RUNTIME["java_version"]
FORBIDDEN_PARTS = {".tools", ".git", ".gradle", ".kotlin", ".idea", ".claude", ".audit", "build", "__pycache__"}
FORBIDDEN_FILES = {"signing.properties", "local.properties", ".env", "id_rsa", "id_ed25519"}
FORBIDDEN_SUFFIXES = {".keystore", ".jks", ".pem", ".p12", ".pfx", ".key", ".7z", ".zip", ".rar", ".gz"}
SOURCE_EXTENSIONS = {".kt", ".kts", ".xml", ".pro", ".toml", ".properties", ".py", ".sh", ".bat"}
ROOT_SOURCE_FILES = {"build.gradle.kts", "settings.gradle.kts", "gradle.properties", "gradlew", "gradlew.bat", "LICENSE"}


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def file_hash(path: Path) -> str:
    result = hashlib.sha256()
    with path.open("rb") as source:
        for block in iter(lambda: source.read(1024 * 1024), b""):
            result.update(block)
    return result.hexdigest()


def stream_hash(source) -> str:
    result = hashlib.sha256()
    for block in iter(lambda: source.read(1024 * 1024), b""):
        result.update(block)
    return result.hexdigest()


def safe_archive_name(raw: str) -> PurePosixPath:
    path = PurePosixPath(raw)
    if (not raw or raw.startswith("/") or "\\" in raw or "\x00" in raw
            or any(part in ("", ".", "..") for part in raw.rstrip("/").split("/"))
            or ":" in path.parts[0]):
        raise ValueError(f"Unsafe archive member path: {raw!r}")
    return path


def selected_source(relative: str) -> bool:
    path = PurePosixPath(relative)
    if relative in ROOT_SOURCE_FILES:
        return True
    return (path.parts[0] in {"app", "shared", "desktop", "tools", "gradle"}
            and path.suffix in SOURCE_EXTENSIONS)


def axml_manifest(data: bytes) -> dict:
    """Read manifest attributes from Android's binary XML string/element chunks."""
    if data.lstrip().startswith(b"<"):
        root = ET.fromstring(data)
        android = "{http://schemas.android.com/apk/res/android}"
        return {"package": root.attrib.get("package"), "versionName": root.attrib.get(android + "versionName"),
                "versionCode": root.attrib.get(android + "versionCode")}
    if len(data) < 8 or struct.unpack_from("<H", data)[0] != 3:
        raise ValueError("APK manifest is not Android binary XML")
    xml_size = struct.unpack_from("<I", data, 4)[0]
    if xml_size != len(data):
        raise ValueError("APK manifest chunk length does not match the file")
    strings = []

    def length8(position):
        if position < 0 or position >= len(data):
            raise ValueError("Manifest string length is outside the file")
        first = data[position]
        if first & 0x80 and position + 1 >= len(data):
            raise ValueError("Manifest string length is truncated")
        return (((first & 0x7f) << 8) | data[position + 1], position + 2) if first & 0x80 else (first, position + 1)

    def length16(position):
        if position < 0 or position + 2 > len(data):
            raise ValueError("Manifest string length is outside the file")
        first = struct.unpack_from("<H", data, position)[0]
        if first & 0x8000 and position + 4 > len(data):
            raise ValueError("Manifest string length is truncated")
        return (((first & 0x7fff) << 16) | struct.unpack_from("<H", data, position + 2)[0], position + 4) if first & 0x8000 else (first, position + 2)

    def string_at(index):
        if index >= len(strings):
            raise ValueError("Manifest string index is outside the pool")
        return strings[index]

    offset = struct.unpack_from("<H", data, 2)[0]
    while offset + 8 <= len(data):
        kind, header_size, size = struct.unpack_from("<HHI", data, offset)
        if header_size < 8 or size < header_size or offset + size > len(data):
            raise ValueError("Malformed manifest XML chunk")
        if kind == 1:
            if header_size < 28:
                raise ValueError("Malformed manifest string pool")
            count, _, flags, text_start = struct.unpack_from("<IIII", data, offset + 8)
            if count > 100000 or header_size + 4 * count > size or text_start < header_size + 4 * count:
                raise ValueError("Manifest string pool is too large")
            for index in range(count):
                relative = struct.unpack_from("<I", data, offset + header_size + 4 * index)[0]
                position = offset + text_start + relative
                if flags & 0x100:
                    _, position = length8(position)
                    length, position = length8(position)
                    end = position + length
                    codec = "utf-8"
                else:
                    length, position = length16(position)
                    end = position + 2 * length
                    codec = "utf-16le"
                if position < offset or end > offset + size:
                    raise ValueError("Manifest string runs outside its pool")
                strings.append(data[position:end].decode(codec, errors="strict"))
        elif kind == 0x102:
            if size < 36:
                raise ValueError("Manifest start element is truncated")
            name = string_at(struct.unpack_from("<I", data, offset + 20)[0])
            if name == "manifest":
                start, step, count = struct.unpack_from("<HHH", data, offset + 24)
                if step < 20 or 16 + start + count * step > size:
                    raise ValueError("Manifest attributes are truncated")
                result = {}
                for index in range(count):
                    attribute = offset + 16 + start + index * step
                    attr_name = string_at(struct.unpack_from("<I", data, attribute + 4)[0])
                    raw = struct.unpack_from("<I", data, attribute + 8)[0]
                    value_type = data[attribute + 15]
                    value = struct.unpack_from("<I", data, attribute + 16)[0]
                    if raw != 0xffffffff:
                        result[attr_name] = string_at(raw)
                    elif value_type == 3:
                        result[attr_name] = string_at(value)
                    elif value_type in (0x10, 0x11, 0x12):
                        result[attr_name] = value
                return result
        offset += size
    raise ValueError("APK manifest element was not found")


def check_zip_duplicates(archive: zipfile.ZipFile) -> None:
    names = archive.namelist()
    if len(names) != len(set(names)):
        raise ValueError("ZIP contains duplicate entry names")
    for name in names:
        safe_archive_name(name)


def verify_fonts(archive, prefix=""):
    fonts = {name: digest(archive.read(prefix + name)) for name in ASSETS if name.startswith("fonts/")}
    if len(fonts) < 3 or any(sha != ASSETS[name] for name, sha in fonts.items()):
        raise ValueError("Missing or unexpected bundled font")
    return fonts


def check_resource_jar(data: bytes, name: str, expected_db: str, version: str) -> dict:
    result = {"name": name}
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        check_zip_duplicates(archive)
        names = set(archive.namelist())
        if "cangjie.dbz" in names:
            actual = digest(archive.read("cangjie.dbz"))
            if actual != expected_db:
                raise ValueError(f"Bundled database differs from sanitized data in {name}")
            notice = "licenses/THIRD-PARTY-NOTICES.txt"
            if notice not in names or not archive.read(notice).strip():
                raise ValueError(f"Third-party license notices are missing in {name}")
            result.update({"font_sha256": verify_fonts(archive), "database_sha256": actual, "third_party_notices_present": True})
        appinfo = "com/cangjie/practice/AppInfo.class"
        if appinfo in names:
            marker = b"\x01" + len(version.encode()).to_bytes(2, "big") + version.encode()
            if marker not in archive.read(appinfo):
                raise ValueError(f"JVM AppInfo does not contain version {version}: {name}")
            result["app_version_present"] = True
    return result


def require_desktop_contents(jars: list[dict], version: str, metadata: list[dict] | None = None) -> dict:
    resources = [item for item in jars if "database_sha256" in item]
    versions = [item for item in jars if item.get("app_version_present")]
    if len(resources) != 1 or len(versions) != 1:
        raise ValueError("Expected exactly one desktop database resource jar and one versioned AppInfo class")
    for item in metadata or []:
        if item.get("version") != version:
            raise ValueError("Linux build-info version does not match this release")
    return {"database_jar": resources[0], "version_jar": versions[0], "build_info": metadata or []}


def verify_apk(path: Path, expected_db: str, version: str) -> dict:
    with zipfile.ZipFile(path) as archive:
        check_zip_duplicates(archive)
        bad = archive.testzip()
        if bad:
            raise ValueError(f"APK ZIP CRC failed: {bad}")
        manifest = axml_manifest(archive.read("AndroidManifest.xml"))
        major, minor, patch = map(int, version.split("."))
        if str(manifest.get("versionCode")) != str(10000 * major + 100 * minor + patch):
            raise ValueError("APK versionCode does not match the source version")
        if manifest.get("versionName") != version or manifest.get("package") != "com.cangjie.practice":
            raise ValueError(f"Unexpected APK package/version: {manifest.get('package')}/{manifest.get('versionName')}")
        db_hash = digest(archive.read("assets/cangjie.dbz"))
        if db_hash != expected_db:
            raise ValueError("APK database does not match sanitized database")
        notice = archive.read("assets/licenses/THIRD-PARTY-NOTICES.txt")
        if not notice.strip():
            raise ValueError("APK third-party notices are empty")
        return {"manifest": manifest, "font_sha256": verify_fonts(archive, "assets/"), "database_sha256": db_hash, "third_party_notices_present": True,
                "zip_crc_passed": True, "signature_verification": "See external apksigner evidence; not performed by this script"}


def verify_windows(path: Path, expected_db: str, version: str) -> dict:
    jars, launchers, configs, runtimes = [], [], [], []
    with zipfile.ZipFile(path) as archive:
        check_zip_duplicates(archive)
        bad = archive.testzip()
        if bad:
            raise ValueError(f"Windows ZIP CRC failed: {bad}")
        for member in archive.infolist():
            name = member.filename
            if name.endswith(".jar"):
                jars.append(check_resource_jar(archive.read(member), name, expected_db, version))
            elif name.endswith(".exe") and "/runtime/" not in name.lower():
                with archive.open(member) as data:
                    if data.read(2) != b"MZ":
                        raise ValueError(f"Windows launcher is not a PE executable: {name}")
                launchers.append(name)
            elif name.endswith("/runtime/release"):
                text = archive.read(member).decode("utf-8")
                if f'JAVA_VERSION="{JAVA_VERSION}"' not in text.splitlines():
                    raise ValueError("Windows runtime does not match the recorded source release")
                runtimes.append(name)
            elif name.endswith(".cfg"):
                text = archive.read(member).decode("utf-8", errors="strict")
                if "app.mainclass=com.cangjie.practice.desktop.MainKt" in text:
                    if f"java-options=-Djpackage.app-version={version}" not in text:
                        raise ValueError("Windows launcher configuration has the wrong app version")
                    configs.append(name)
    if not launchers or len(configs) != 1 or len(runtimes) != 1:
        raise ValueError("Windows package is missing its application launcher, configuration or runtime")
    return {**require_desktop_contents(jars, version), "launchers": launchers, "launcher_configuration": configs[0],
            "java_version": JAVA_VERSION, "zip_crc_passed": True, "native_runtime_tested_by_this_script": False}


def radical_sources(root: Path) -> set[str]:
    directory = root / "third_party/data/radicals"
    manifest = json.loads((directory / "manifest.json").read_text(encoding="utf-8"))
    if len(manifest["files"]) != 217:
        raise ValueError("Incorrect radical source count")
    expected = {"third_party/data/radicals/manifest.json", "tools/audit_radicals.py"}
    for name, record in manifest["files"].items():
        if not re.fullmatch(r"Cjr5?m-[a-z]\d+\.svg", name) or file_hash(directory / name) != record["sha256"]:
            raise ValueError(f"Invalid radical source: {name}")
        expected.add("third_party/data/radicals/" + name)
    for name in ("AuxGlyphs.kt", "CangjieRadicals.kt"):
        expected.add("shared/src/jvmCommonMain/kotlin/com/cangjie/practice/data/" + name)
    return expected


def verify_linux_tar(archive: tarfile.TarFile, expected_db: str, version: str) -> dict:
    jars, metadata, launchers, sources, runtime_files = [], [], [], set(), []
    names, directories = set(), set()
    for member in archive:
        path = safe_archive_name(member.name)
        name = str(path)
        if path.parent.parts and str(path.parent) not in directories:
            raise ValueError(f"Linux entry precedes its parent directory: {name}")
        if member.isdir():
            directories.add(name)
        if name in names:
            raise ValueError(f"Duplicate Linux archive entry: {name}")
        names.add(name)
        if not member.isfile():
            continue
        if name.endswith(".jar"):
            with archive.extractfile(member) as data:
                jars.append(check_resource_jar(data.read(), name, expected_db, version))
        elif name.endswith("/share/build-info.json"):
            with archive.extractfile(member) as data:
                metadata.append(json.load(data))
        elif name.endswith("/bin/cangjie-practice"):
            with archive.extractfile(member) as data:
                content = data.read()
            if not member.mode & 0o111 or b"com.cangjie.practice.desktop.MainKt" not in content:
                raise ValueError("Linux launch script is invalid or lacks executable permission")
            launchers.append(name)
        elif name.endswith("/lib/runtime/release"):
            with archive.extractfile(member) as data:
                if f'JAVA_VERSION="{JAVA_VERSION}"' not in data.read().decode("utf-8").splitlines():
                    raise ValueError("Unexpected Linux runtime")
            runtime_files.append(name)
        elif "/share/sources/" in name:
            relative = name.split("/share/sources/", 1)[1]
            path = ROOT.joinpath(*safe_archive_name(relative).parts)
            with archive.extractfile(member) as data:
                if not path.is_file() or stream_hash(data) != file_hash(path):
                    raise ValueError(f"Linux source kit differs from workspace at {relative}")
            sources.add(relative)
    required = {"third_party/data/cjkvi-ids/ids.txt", "third_party/data/cjkvi-ids/ids-ext-cdef.txt",
                "third_party/data/cangjie/manifest.json", "third_party/data/cangjie/cj3_supplement.txt",
                "third_party/data/cangjie/Cangjie5.txt", "tools/build_split.py", "tools/rebuild_dictionary.py",
                "tools/commercial_data.py", "tools/verify_readings.py", "tools/compare_dictionaries.py"}
    required.update(radical_sources(ROOT))
    required.update({"tools/regional_frequency.py", "tools/regional_forms.py"})
    if len(metadata) != 1 or len(launchers) != 1 or len(runtime_files) != 1 or not required <= sources:
        raise ValueError("Linux package is missing build-info, launcher, runtime or dictionary sources")
    if metadata[0].get("jre", {}).get("sha256") != RUNTIME["linux_jre"]["sha256"]:
        raise ValueError("Linux runtime SHA-256 provenance mismatch")
    return {**require_desktop_contents(jars, version, metadata), "launcher": launchers[0],
            "source_kit_files": len(sources), "java_version": JAVA_VERSION, "native_runtime_tested_by_this_script": False}


def ar_members(path: Path) -> dict[str, tuple[int, int]]:
    result = {}
    with path.open("rb") as source:
        if source.read(8) != b"!<arch>\n":
            raise ValueError("Debian package is not an ar archive")
        while source.tell() < path.stat().st_size:
            header = source.read(60)
            if len(header) != 60 or header[58:] != b"`\n":
                raise ValueError("Malformed Debian ar header")
            name = header[:16].decode("ascii").strip().rstrip("/")
            size = int(header[48:58])
            if size < 0 or source.tell() + size > path.stat().st_size or name in result:
                raise ValueError("Malformed/duplicate Debian ar member")
            result[name] = (source.tell(), size)
            source.seek(size + size % 2, io.SEEK_CUR)
    return result


class BoundedReader:
    def __init__(self, source, remaining: int):
        self.source = source
        self.remaining = remaining

    def read(self, size=-1):
        size = self.remaining if size < 0 else min(size, self.remaining)
        data = self.source.read(size)
        self.remaining -= len(data)
        return data


def verify_deb(path: Path, expected_db: str, version: str) -> dict:
    members = ar_members(path)
    required = {"debian-binary", "control.tar.gz", "data.tar.gz"}
    if set(members) != required:
        raise ValueError("Unexpected Debian archive structure")
    with path.open("rb") as source:
        offset, length = members["debian-binary"]
        source.seek(offset)
        if source.read(length) != b"2.0\n":
            raise ValueError("Unsupported Debian package format")
        offset, length = members["control.tar.gz"]
        source.seek(offset)
        if length > 1024 * 1024:
            raise ValueError("Debian control archive is unexpectedly large")
        with tarfile.open(fileobj=io.BytesIO(source.read(length)), mode="r:gz") as control:
            text = control.extractfile("control").read().decode("utf-8")
            if not control.getmember("md5sums").size:
                raise ValueError("Empty dpkg verification manifest")
        fields = dict(line.split(": ", 1) for line in text.splitlines() if ": " in line and not line.startswith(" "))
        if (fields.get("Package"), fields.get("Version"), fields.get("Architecture")) != ("cangjie-practice", version, "amd64"):
            raise ValueError("Debian package control has the wrong package/version/architecture")
        offset, length = members["data.tar.gz"]
        source.seek(offset)
        with tarfile.open(fileobj=BoundedReader(source, length), mode="r|gz") as data:
            contents = verify_linux_tar(data, expected_db, version)
        return {"control": fields, **contents}


def verify_source(path: Path, root: Path, version: str) -> dict:
    top = f"cangjie-practice-{version}"
    hashes, names, forbidden = {}, set(), []
    required = {"build.gradle.kts", "settings.gradle.kts", "gradle.properties", "LICENSE",
                "app/src/main/assets/cangjie.dbz", "app/src/main/assets/licenses/THIRD-PARTY-NOTICES.txt"}
    required.update("app/src/main/assets/" + name for name in ASSETS if name.startswith("fonts/"))
    required.update({"gradle/assets.properties", "desktop/src/windows/launcher.manifest", "third_party/data/cangjie/manifest.json",
                     "third_party/data/cangjie/cj3_supplement.txt", "third_party/data/cangjie/Cangjie5.txt",
                     "third_party/data/cangjie/cj3.txt", "third_party/data/cangjie/cj3-special.txt",
                     "tools/requirements-font-audit.txt", "tools/requirements-dictionary.txt", "tools/requirements-icons.txt",
                     "tools/rebuild_dictionary.py", "tools/audit_dictionary.py", "tools/audit_fonts.py",
                     "third_party/data/cjkvi-ids/ids.txt", "third_party/data/cjkvi-ids/ids-ext-cdef.txt",
                     "docs/DICTIONARY.md", "docs/dictionary-rebuild.json", "docs/BASELINE.md",
                     "tools/audit_radicals.py", f"docs/radicals-{version}.json", f"docs/font-audit-{version}.json",
                     f"docs/RELEASE-{version}.md", f"docs/release-validation-{version}.json",
                     "docs/runtime-source.json", "tools/compare_dictionaries.py", "gradle/wrapper/gradle-wrapper.jar"})
    required.update(radical_sources(root))
    required.update({"docs/REGIONAL-FORMS.md", "docs/REGIONAL-FREQUENCY.md",
                     "tools/regional_forms.py", "tools/regional_frequency.py"})
    required.update(f"shared/src/jvmCommonMain/kotlin/com/cangjie/practice/data/{name}.kt"
                    for name in ("RegionalForms", "RegionalFormIndex", "RegionalFrequency", "PracticeOptions"))
    relative_names = set()
    database_hash = None
    with tarfile.open(path, "r:gz") as archive:
        for member in archive:
            name = safe_archive_name(member.name)
            if str(name) in names:
                raise ValueError(f"Duplicate source entry: {name}")
            names.add(str(name))
            if name.parts[0] != top:
                raise ValueError("Source archive top-level directory has the wrong version")
            relative = PurePosixPath(*name.parts[1:])
            if str(relative) == ".":
                continue
            relative_names.add(str(relative))
            leaf = relative.name.lower()
            if ({part.lower() for part in relative.parts} & FORBIDDEN_PARTS or leaf in FORBIDDEN_FILES
                    or leaf.startswith(".env.") or relative.suffix.lower() in FORBIDDEN_SUFFIXES):
                forbidden.append(str(relative))
            if not member.isdir() and not member.isfile():
                raise ValueError(f"Source archive contains a link/device: {relative}")
            if member.isfile():
                with archive.extractfile(member) as source:
                    actual = stream_hash(source)
                current = root.joinpath(*relative.parts)
                if not current.is_file() or file_hash(current) != actual:
                    raise ValueError(f"Source archive differs from the current workspace: {relative}")
                if str(relative) == "app/src/main/assets/cangjie.dbz":
                    database_hash = actual
                else:
                    hashes[str(relative)] = {"sha256": actual, "size": member.size}
    if forbidden:
        raise ValueError("Forbidden private/build files in source archive: " + ", ".join(forbidden[:20]))
    if required - relative_names:
        raise ValueError("Source archive is missing required inputs: " + ", ".join(sorted(required - relative_names)))
    # Catch a source archive that quietly omits a newly added Kotlin module/file.
    expected = set()
    for directory in ("app", "shared", "desktop", "tools", "gradle"):
        for file in (root / directory).rglob("*"):
            relative = file.relative_to(root)
            if file.is_file() and not {part.lower() for part in relative.parts} & FORBIDDEN_PARTS and selected_source(relative.as_posix()):
                expected.add(relative.as_posix())
    expected.update(name for name in ROOT_SOURCE_FILES if (root / name).is_file())
    if expected - hashes.keys():
        raise ValueError("Current source files omitted from source archive: " + ", ".join(sorted(expected - hashes.keys())[:20]))
    return {"source_files": hashes, "source_file_count": len(hashes), "source_workspace_match": True,
            "database_sha256": database_hash, "private_and_build_path_scan_passed": True}


def test_results(root: Path) -> dict:
    files = sorted((root / "shared/build/test-results/desktopTest").glob("TEST-*.xml"))
    if not files:
        return {"available": False, "passed": False, "error": "No desktopTest XML results found"}
    suites = []
    errors = []
    for path in files:
        try:
            suite = ET.parse(path).getroot()
            suites.append({"name": suite.attrib.get("name"),
                           **{key: int(suite.attrib.get(key, "0")) for key in ("tests", "failures", "errors", "skipped")},
                           "timestamp": suite.attrib.get("timestamp"), "result_sha256": file_hash(path)})
        except (ET.ParseError, ValueError) as error:
            errors.append({"file": path.name, "error": str(error)})
    totals = {key: sum(suite[key] for suite in suites) for key in ("tests", "failures", "errors", "skipped")}
    return {"available": True, "passed": bool(suites) and totals["tests"] > totals["skipped"] and not errors and not totals["failures"] and not totals["errors"],
            **totals, "suites": suites, "parse_errors": errors,
            "scope": "Shared JVM desktop tests; not Android device or Linux graphical acceptance tests"}


def validation_evidence(root: Path, version: str) -> dict:
    for path in (root / f"docs/release-validation-{version}.json", root / "docs/release-validation.json"):
        if not path.is_file():
            continue
        evidence = json.loads(path.read_text(encoding="utf-8-sig"))
        if evidence.get("version") == version:
            return {"provided": True, "file": path.relative_to(root).as_posix(), "sha256": file_hash(path),
                    "reported_results": evidence,
                    "note": "External validation evidence supplied by the build workflow; not rerun by this script"}
    return {"provided": False, "native_platform_results": "not supplied"}


def verify(root: Path, version: str, expected_db: str) -> dict:
    if not re.fullmatch(r"\d+\.\d+\.\d+", version):
        raise ValueError("Version must be major.minor.patch")
    dist = root / "dist"
    dist.mkdir(parents=True, exist_ok=True)
    current_database = file_hash(root / "app/src/main/assets/cangjie.dbz")
    if current_database != expected_db:
        raise ValueError("Current workspace database does not match the expected sanitized profile")
    required = [
        ("android_apk", root / "apk" / f"倉頡練習-{version}.apk", lambda path: verify_apk(path, expected_db, version)),
        ("windows_portable", dist / f"CangjiePractice-{version}-windows-x64.zip", lambda path: verify_windows(path, expected_db, version)),
        ("linux_portable", dist / f"cangjie-practice-{version}-linux-x64.tar.gz", None),
        ("linux_debian", dist / f"cangjie-practice_{version}_amd64.deb", lambda path: verify_deb(path, expected_db, version)),
        ("source", dist / f"倉頡練習-{version}-src.tar.gz", lambda path: verify_source(path, root, version)),
    ]
    artifacts, failures, source_hashes = [], [], None
    for kind, path, verifier in required:
        label = path.relative_to(dist).as_posix() if path.is_relative_to(dist) else "../" + path.relative_to(root).as_posix()
        if not path.is_file():
            failures.append({"kind": kind, "path": label, "error": "Required current-version artifact is missing"})
            continue
        record = {"kind": kind, "path": label, "size": path.stat().st_size, "sha256": file_hash(path)}
        try:
            if kind == "linux_portable":
                with tarfile.open(path, "r:gz") as archive:
                    contents = verify_linux_tar(archive, expected_db, version)
            else:
                contents = verifier(path)
            if kind == "source":
                source_hashes = contents.pop("source_files")
                if contents["database_sha256"] != expected_db:
                    raise ValueError("Source package database does not match this release")
            record.update({"verified": True, "contents": contents})
        except (OSError, ValueError, KeyError, EOFError, ET.ParseError, struct.error, tarfile.TarError,
                zipfile.BadZipFile, UnicodeError) as error:
            record.update({"verified": False, "error": str(error)})
            failures.append({"kind": kind, "path": label, "error": str(error)})
        artifacts.append(record)
    seen = {item["path"] for item in artifacts}
    runtime_metadata_path = root / "docs/runtime-source.json"
    runtime_metadata = json.loads(runtime_metadata_path.read_text(encoding="utf-8-sig")) if runtime_metadata_path.is_file() else {}
    for path in sorted(dist.iterdir()):
        include = path.name in {f"CangjiePractice-{version}.exe", f"CangjiePractice-{version}.msi"}
        runtime_source = path.name == runtime_metadata.get("archive") if runtime_metadata else bool(re.fullmatch(r"OpenJDK.*sources.*\.(?:tar\.gz|zip)", path.name))
        if path.is_file() and (include or runtime_source) and path.name not in seen:
            item = {"kind": "runtime_sources" if runtime_source else "windows_installer",
                    "path": path.name, "size": path.stat().st_size, "sha256": file_hash(path),
                    "verified": "hash only; native installer execution/source correspondence not checked"}
            if runtime_source and runtime_metadata:
                item["upstream_record"] = runtime_metadata
                item["recorded_upstream_hash_matches"] = item["sha256"] == runtime_metadata.get("sha256")
                if not item["recorded_upstream_hash_matches"]:
                    failures.append({"kind": "runtime_sources", "path": path.name,
                                     "error": "Runtime source hash differs from the recorded official download"})
            elif include:
                with path.open("rb") as source:
                    signature = source.read(8)
                expected = b"MZ" if path.suffix.lower() == ".exe" else b"\xd0\xcf\x11\xe0\xa1\xb1\x1a\xe1"
                item["installer_file_signature_valid"] = signature.startswith(expected)
                if not item["installer_file_signature_valid"]:
                    failures.append({"kind": "windows_installer", "path": path.name,
                                     "error": "Installer does not have the expected executable/container signature"})
            artifacts.append(item)
    extra = {f"CangjiePractice-{version}.exe", f"CangjiePractice-{version}.msi", RUNTIME["archive"]}
    for missing in sorted(extra - {item["path"] for item in artifacts}):
        failures.append({"kind": "required_distribution_file", "path": missing, "error": "Missing file"})
    tests = test_results(root)
    if not tests["passed"]:
        failures.append({"kind": "shared_tests", "error": "Shared JVM test results are absent, invalid, or failing"})
    manifest = {"application": "Cangjie Practice", "version": version, "verified": not failures,
                "database_profile": "without-wordshk-dictionary-v1", "database_sha256": expected_db,
                "artifacts": artifacts, "failures": failures, "source_files": source_hashes or {},
                "shared_jvm_test_results": tests, "external_validation": validation_evidence(root, version),
                "limitations": ["This script inspects archives and does not execute applications or installers.",
                                "APK cryptographic signature verification must be supplied by apksigner evidence.",
                                "License clearance is documented separately; hashes are not a legal conclusion."]}
    sums = "".join(f"{item['sha256']}  {item['path']}\n" for item in artifacts)
    (dist / f"SHA256SUMS-{version}.txt").write_text(sums, encoding="utf-8", newline="\n")
    (dist / f"release-manifest-{version}.json").write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return manifest


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=ROOT)
    parser.add_argument("--version", default=None)
    parser.add_argument("--expected-db-sha256", default=EXPECTED_DB)
    parser.add_argument("--allow-missing", action="store_true", help="Write partial evidence without a nonzero exit code; manifest still records failures")
    args = parser.parse_args()
    version = args.version
    if version is None:
        text = (args.root / "gradle.properties").read_text(encoding="utf-8-sig")
        match = re.search(r"^CJ_VERSION=(.*)$", text, flags=re.MULTILINE)
        if match is None:
            parser.error("CJ_VERSION is missing")
        version = match.group(1).strip()
    try:
        result = verify(args.root.resolve(), version, args.expected_db_sha256)
    except (OSError, ValueError, KeyError, json.JSONDecodeError) as error:
        parser.exit(1, f"Release verification failed: {error}\n")
    print(json.dumps({"version": version, "verified": result["verified"],
                      "artifact_count": len(result["artifacts"]), "failures": result["failures"]}, indent=2))
    if not result["verified"] and not args.allow_missing:
        parser.exit(1)


if __name__ == "__main__":
    main()
