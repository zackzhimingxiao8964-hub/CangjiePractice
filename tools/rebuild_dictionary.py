"""Build a complete candidate database using staged inputs, without writing to the app."""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

import commercial_data
from audit_dictionary import verify_unicode

TOOLS = Path(__file__).resolve().parent
ROOT = TOOLS.parent
DEFAULT = ROOT / ".tools" / "dictionary-candidate"


def rebuild(output, report):
    output, report = output.resolve(), report.resolve()
    if len({output, report, commercial_data.BUNDLE.resolve()}) != 3:
        raise ValueError("Use separate candidate, report, and shipped asset paths")
    data = TOOLS / "data"
    verify_unicode(data / "UnicodeData.txt")
    sources = [data / name for name in ("UnicodeData.txt", "cedict_ts.u8", "cccedict-canto-readings.txt", "SUBTLEX-CH-WF",
        "wordshk-wordfreq.csv", "HKVariants.txt", "TWVariants.txt", "ids.txt", "ids-ext-cdef.txt")]
    sources += [data / "unihan" / ("Unihan_" + name + ".txt") for name in
                ("Readings", "DictionaryLikeData", "IRGSources", "OtherMappings", "Variants")]
    import meanings
    sources.append(Path(meanings._xlsx_path()))
    inputs = {p.relative_to(data).as_posix(): commercial_data.sha256(p) for p in sources}
    for name, digest in commercial_data.ids_digests().items():
        if inputs[name] != digest:
            raise ValueError(f"{name} differs from the packaged IDS input")
    with tempfile.TemporaryDirectory(prefix="cangjie-dictionary-") as work:
        env = dict(os.environ, CJ_DB_WORKDIR=work, PYTHONHASHSEED="0", PYTHONUTF8="1")
        def run(script, *args):
            subprocess.run([sys.executable, "-X", "utf8", str(TOOLS / script), *args], check=True, env=env)
        for stage in ("build_db.py", "patch_meanings.py", "patch_lexicon.py"):
            run(stage)
        bundle = Path(work) / "cangjie.db.gz"
        check_file = bundle.with_name("cangjie.dbz")
        bundle.rename(check_file)
        bundle = check_file
        run("verify_readings.py", str(bundle))
        report.parent.mkdir(parents=True, exist_ok=True)
        result = commercial_data.build(bundle, output, report)
        result["source_inputs_sha256"] = inputs
        result["source_python"] = sys.version.split(" ")[0]
        report.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        return result


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=DEFAULT / "cangjie.dbz")
    parser.add_argument("--report", type=Path, default=DEFAULT / "full-build.json")
    arg = parser.parse_args()
    result = rebuild(arg.output, arg.report)
    print(json.dumps({"sha256": result["output_sha256"], "counts": result["after"]}, indent=2))
