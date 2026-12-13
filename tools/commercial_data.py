#!/usr/bin/env python3
"""Build an auditable release-data variant without words.hk dictionary content.

Verification and code-only updates of v12 need only the standard library.
Generating the v12 pronunciation data needs tools/requirements-dictionary.txt.
The input database and source downloads are never
changed; --apply first preserves the original bundle in .tools/original-data/.
This removes a known non-commercial dependency, not a declaration that all
other licenses or the application as a whole have been legally cleared.
"""
from __future__ import annotations

import argparse
from contextlib import closing
import gzip
import hashlib
import json
import os
from pathlib import Path
import shutil
import sqlite3
import tempfile

import build_split
import cangjie_aliases
import code_tables
import lexicon
import meanings
import taiwan_readings

ROOT = Path(__file__).resolve().parent.parent
BUNDLE = ROOT / "app/src/main/assets/cangjie.dbz"
MAX_DATABASE_BYTES = 256 * 1024 * 1024
PROFILE = "without-wordshk-dictionary-v1"
DB_VERSION = "12"


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as source:
        for chunk in iter(lambda: source.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def unpack(source: Path, output: Path) -> None:
    count = 0
    with gzip.open(source, "rb") as compressed, output.open("wb") as target:
        for chunk in iter(lambda: compressed.read(65536), b""):
            count += len(chunk)
            if count > MAX_DATABASE_BYTES:
                raise ValueError("Database exceeds 256 MiB decompressed limit")
            target.write(chunk)


def inspect(db: sqlite3.Connection) -> dict:
    required = {"chars", "codes", "words", "cw", "meta", "split"}
    tables = {row[0] for row in db.execute("SELECT name FROM sqlite_master WHERE type='table'")}
    if not required <= tables:
        raise ValueError("Unexpected database schema; required tables are missing")
    columns = {row[1] for row in db.execute("PRAGMA table_info(chars)")}
    if not {"cp", "tier", "yue", "en", "df", "jp", "py", "bpmf", "rsrc"} <= columns:
        raise ValueError("Unexpected character schema")
    integrity = [row[0] for row in db.execute("PRAGMA integrity_check")]
    if integrity != ["ok"]:
        raise ValueError("SQLite integrity check failed: " + repr(integrity))
    count = lambda sql: db.execute(sql).fetchone()[0]
    return {
        "chars": count("SELECT COUNT(*) FROM chars"),
        "codes": count("SELECT COUNT(*) FROM codes"),
        "splits": count("SELECT COUNT(*) FROM split"),
        "words": count("SELECT COUNT(*) FROM words"),
        "word_links": count("SELECT COUNT(*) FROM cw"),
        "wordshk_chars": count("SELECT COUNT(*) FROM chars WHERE COALESCE(yue,'')<>''"),
        "wordshk_words": count("SELECT COUNT(*) FROM words WHERE (src & 1)<>0"),
        "wordshk_glosses": count("SELECT COUNT(*) FROM words WHERE COALESCE(yue,'')<>'' OR COALESCE(hen,'')<>''"),
        "orphan_links": count("SELECT COUNT(*) FROM cw LEFT JOIN words ON cw.w=words.w WHERE words.w IS NULL"),
        "integrity": "ok",
    }


def check_release_data(db: sqlite3.Connection, counts: dict) -> None:
    if any(counts[key] for key in ("wordshk_chars", "wordshk_words", "wordshk_glosses", "orphan_links")):
        raise ValueError("Release bundle contains excluded dictionary data or orphan word links")
    if db.execute("SELECT COUNT(*) FROM words WHERE src<>2").fetchone()[0]:
        raise ValueError("Release bundle has unexpected word provenance")


def regenerate(db: sqlite3.Connection) -> dict:
    before = inspect(db)
    known = {chr(row[0]) for row in db.execute("SELECT cp FROM chars WHERE tier>0 ORDER BY cp")}
    ced_chars, ced_words = lexicon.load_cedict(progress=None)
    # No words.hk dictionary is opened, even when it exists in tools/data/.
    # The separately published public-domain frequency table remains a ranking
    # input; dictionary text, headword selection bonuses and readings are absent.
    words, links = lexicon.build_words(
        known, {}, ced_words, lexicon.load_canto(),
        lexicon.load_subtlex(), lexicon.load_hkfreq(), progress=None,
    )
    pinyin = {chr(cp): (py or "").lower() for cp, py in db.execute("SELECT cp,py FROM chars ORDER BY cp")}
    db.execute("PRAGMA secure_delete=ON")
    with db:
        db.execute("UPDATE chars SET yue=NULL, en=NULL")
        db.executemany("UPDATE chars SET en=? WHERE cp=?", [
            (lexicon.pack_cedict_char(ced_chars[ch], pinyin.get(ch, "")), ord(ch))
            for ch in sorted(ced_chars)
        ])
        db.execute("DELETE FROM cw")
        db.execute("DELETE FROM words")
        db.executemany("INSERT INTO words(w,jp,py,en,yue,hen,src) VALUES(?,?,?,?,?,?,?)", [
            (word, item["jp"], item["py"], item["en"], "", "", lexicon.SRC_CEDICT)
            for word, item in sorted(words.items())
        ])
        db.executemany("INSERT INTO cw(cp,r,w) VALUES(?,?,?)", [
            (ord(char), rank, word)
            for char, examples in sorted(links.items())
            for rank, word in enumerate(examples)
        ])
        count = lambda sql: str(db.execute(sql).fetchone()[0])
        aliases_added = cangjie_aliases.apply(db)
        metadata = {
            "version": "10",  # synchronize() promotes the staging database.
            "data_profile": PROFILE,
            "yue_chars": "0",
            "wordshk_words": "0",
            "word_count": str(len(words)),
            "word_chars": str(len(links)),
            "en_chars": count("SELECT COUNT(*) FROM chars WHERE COALESCE(en,'')<>''"),
            "df_or_en_chars": count("SELECT COUNT(*) FROM chars WHERE tier>0 AND (COALESCE(df,'')<>'' OR COALESCE(en,'')<>'')"),
            "dictionary_sources": "CC-CEDICT (CC BY-SA 4.0); CC-Canto readings (CC BY-SA 3.0); MOE (CC BY-ND 3.0 TW); Unihan (Unicode v3)",
            "ids_license_review": "CHISE/CJKVI-derived splits and phonetic readings retained; see docs/COMMERCIAL-READINESS.md",
        }
        db.executemany("INSERT OR REPLACE INTO meta(k,v) VALUES(?,?)", sorted(metadata.items()))
    db.execute("VACUUM")
    after = inspect(db)
    check_release_data(db, after)
    if (any(before[key] != after[key] for key in ("chars", "splits"))
            or after["codes"] != before["codes"] + aliases_added):
        raise ValueError("Sanitization unexpectedly changed character/code/split coverage")
    cangjie_aliases.verify(db)
    return {"before": before, "after": after}


def upgrade_codes(db: sqlite3.Connection) -> dict:
    """Apply the code-table update to an already sanitized release database."""
    before = inspect(db)
    metadata = dict(db.execute("SELECT k,v FROM meta"))
    if metadata.get("data_profile") != PROFILE or metadata.get("version") not in ("9", "10", "11", DB_VERSION):
        raise ValueError("Code update requires a sanitized version 9 through 12 database")
    check_release_data(db, before)
    with db:
        changes = code_tables.synchronize(db)
        db.execute("UPDATE meta SET v=? WHERE k='version' AND v<>?", (DB_VERSION, DB_VERSION))
        after = inspect(db)
        delta = sum(c["added_codes"] - c["removed_codes"] for c in changes.values())
        if after != {**before, "codes": before["codes"] + delta}:
            raise ValueError("Code update unexpectedly changed dictionary coverage")
        cangjie_aliases.verify(db)
    if any(c["changed_characters"] for c in changes.values()):
        db.execute("VACUUM")
    return {"before": before, "after": after, "code_changes": changes}


def ids_digests() -> dict:
    base = ROOT / "third_party/data/cjkvi-ids"
    expected = json.loads((base / "manifest.json").read_bytes())["files"]
    actual = {name: sha256(base / name) for name in ("ids.txt", "ids-ext-cdef.txt")}
    if any(sha != expected[name]["sha256"] for name, sha in actual.items()):
        raise ValueError("IDS digest differs from the pinned manifest")
    return actual


def refresh_splits(db: sqlite3.Connection, force: bool = False) -> dict:
    """Realign existing teaching data after table changes, and reject coverage loss."""
    metadata = dict(db.execute("SELECT k,v FROM meta"))
    if metadata.get("split_profile") == build_split.SPLIT_PROFILE and not force:
        return {}
    ids_dir = ROOT / "third_party/data/cjkvi-ids"
    ids = build_split.load_ids([ids_dir / p for p in ("ids.txt", "ids-ext-cdef.txt")])
    rows = db.execute("SELECT cp,cj3,cj5,p3,p5 FROM chars ORDER BY cp").fetchall()
    splits = build_split.generated_splits(rows, ids)
    changes = {}
    for gen, new in splits.items():
        previous = {chr(cp): (op, code, parts) for cp, op, code, parts in db.execute(
            "SELECT cp,op,code,parts FROM split WHERE gen IN (0,?)", (gen,))}
        if not previous.keys() <= new.keys():
            raise ValueError(f"Generation {gen} lost teaching splits. Review the proposed data before release.")
        changed = sorted(ch for ch in previous if previous[ch] != new[ch])
        changes[gen] = {
            "before": len(previous), "after": len(new), "added": len(new) - len(previous),
            "changed": len(changed), "removed": 0,
            "changed_codes": {ch: [previous[ch][1], new[ch][1]] for ch in changed if previous[ch][1] != new[ch][1]},
            "inferred_segments_before": sum(row[2][2::3].count("L") for row in previous.values()),
            "inferred_segments_after": sum(row[2][2::3].count("L") for row in new.values()),
        }
    with db:
        db.execute("DELETE FROM split")
        db.executemany("INSERT INTO split(cp,gen,op,code,parts) VALUES(?,?,?,?,?)", build_split.split_records(splits))
        db.executemany("INSERT OR REPLACE INTO meta VALUES(?,?)", [
            ("split_profile", build_split.SPLIT_PROFILE), ("split3", str(len(splits[3]))),
            ("split5", str(len(splits[5]))),
        ])
    db.execute("VACUUM")
    return changes


def build(source: Path, output: Path, report_path: Path, apply: bool = False, codes_only: bool = False) -> dict:
    source = source.resolve()
    output = output.resolve()
    report_path = report_path.resolve()
    if len({source, output, report_path}) != 3 or BUNDLE.resolve() in {output, report_path}:
        raise ValueError("Use separate input, output and report files. Only --apply can replace the bundled asset.")
    ids_hashes = ids_digests()
    source_hash = sha256(source)
    inputs = ["cedict_ts.u8", "cccedict-canto-readings.txt", "SUBTLEX-CH-WF", "wordshk-wordfreq.csv"]
    hashes = {} if codes_only else {name: sha256(ROOT / "tools/data" / name) for name in inputs}
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="cj-commercial-") as temporary:
        raw = Path(temporary) / "cangjie.db"
        unpack(source, raw)
        with closing(sqlite3.connect(raw)) as db:
            words = None if codes_only else regenerate(db)
            results = upgrade_codes(db)
            results["split_changes"] = refresh_splits(
                db, force=any(c["changed_characters"] for c in results["code_changes"].values()))
            if not codes_only or dict(db.execute("SELECT k,v FROM meta")).get("bpmf_profile") != taiwan_readings.PROFILE:
                for path in (Path(meanings._xlsx_path()), ROOT / "tools/data" / lexicon.CEDICT_FILE):
                    hashes[path.name] = sha256(path)
                results["taiwan_readings"] = taiwan_readings.install(db)
            else:
                results["taiwan_readings"] = taiwan_readings.verify(db)
            results["after"] = inspect(db)
            if words:
                results["before"] = words["before"]
            from audit_dictionary import audit
            results["validation"] = audit(db)
        compressed = Path(temporary) / "cangjie.dbz"
        with raw.open("rb") as data, compressed.open("wb") as target:
            # Empty filename and fixed mtime make the gzip header reproducible.
            with gzip.GzipFile(filename="", fileobj=target, mode="wb", compresslevel=9, mtime=0) as stream:
                shutil.copyfileobj(data, stream, 65536)
        with tempfile.NamedTemporaryFile(dir=output.parent, prefix=".cj-data-", delete=False) as staging:
            staging_path = Path(staging.name)
            with compressed.open("rb") as data:
                shutil.copyfileobj(data, staging, 65536)
        try:
            os.replace(staging_path, output)
        finally:
            staging_path.unlink(missing_ok=True)
    report = {
        "profile": PROFILE,
        "database_version": DB_VERSION,
        "source_sha256": source_hash,
        "source_inputs_sha256": hashes,
        "split_inputs_sha256": ids_hashes,
        "code_inputs": json.loads((code_tables.DATA / "manifest.json").read_bytes()),
        "cangjie_3_alias_source": cangjie_aliases.SOURCE,
        "output_sha256": sha256(output),
        "output_bytes": output.stat().st_size,
        **results,
        "retained_license_review": [
            "CHISE/CJKVI IDS: GPLv2 / CHISE terms, corresponding source data and conversion scripts must accompany distribution; application combination review outstanding",
            "CC-CEDICT: adapted dictionary data CC BY-SA 4.0; CC-Canto readings CC BY-SA 3.0",
            "MOE definitions and readings: original text retained under CC BY-ND 3.0 TW",
        ],
    }
    if apply:
        backup_dir = ROOT / ".tools/original-data"
        backup_dir.mkdir(parents=True, exist_ok=True)
        original_hash = sha256(BUNDLE)
        backup = backup_dir / ("cangjie-" + original_hash + ".dbz")
        if not backup.exists():
            shutil.copy2(BUNDLE, backup)
        if sha256(backup) != original_hash:
            raise ValueError("Original bundle backup verification failed")
        replacement = BUNDLE.with_suffix(".dbz.new")
        shutil.copyfile(output, replacement)
        os.replace(replacement, BUNDLE)
        report["applied"] = True
        report["backup_relative_path"] = str(backup.relative_to(ROOT)).replace("\\", "/")
    report_path.parent.mkdir(parents=True, exist_ok=True)
    report_path.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    return report


def verify(source: Path) -> dict:
    """Verify a shipped bundle without requiring the raw dictionary downloads."""
    with tempfile.TemporaryDirectory(prefix="cj-data-check-") as temporary:
        raw = Path(temporary) / "cangjie.db"
        unpack(source, raw)
        with closing(sqlite3.connect(raw)) as db:
            result = inspect(db)
            metadata = dict(db.execute("SELECT k,v FROM meta"))
            if metadata.get("data_profile") != PROFILE or metadata.get("version") != DB_VERSION:
                raise ValueError("Database does not have the expected sanitized release profile")
            check_release_data(db, result)
            cangjie_aliases.verify(db)
            result["taiwan_readings"] = taiwan_readings.verify(db)
    return {"profile": PROFILE, "sha256": sha256(source), "bytes": source.stat().st_size, **result}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", type=Path, default=BUNDLE)
    parser.add_argument("--output", type=Path, default=ROOT / ".tools/commercial-data/cangjie.dbz")
    parser.add_argument("--report", type=Path, default=ROOT / ".tools/commercial-data/audit.json")
    parser.add_argument("--apply", action="store_true", help="Back up and atomically replace the bundled database")
    parser.add_argument("--check", action="store_true", help="Verify the input bundle only; no source downloads or writes")
    parser.add_argument("--codes-only", action="store_true", help="Keep existing word list. Older versions also need MOE and CC-CEDICT inputs for v12 readings.")
    args = parser.parse_args()
    if args.check:
        if args.apply or args.codes_only:
            parser.error("--check cannot be combined with --apply or --codes-only")
        print(json.dumps(verify(args.input), indent=2))
        return
    result = build(args.input, args.output, args.report, args.apply, args.codes_only)
    print(json.dumps({key: result[key] for key in ("profile", "output_sha256", "output_bytes", "before", "after")}, indent=2))


if __name__ == "__main__":
    main()
