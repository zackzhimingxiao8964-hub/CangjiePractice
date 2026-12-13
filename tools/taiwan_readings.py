"""Add Taiwan readings while preserving all source columns and Cangjie mappings.

The character definitions already contain the original MOE 注音一式 fields.
For examples, match the entire headword in the same MOE workbook. Only fall
back to the exact CC-CEDICT numbered pronunciation chosen for that word,
before its syllable boundaries have been erased by pinyin formatting.
"""
import collections
import re

import lexicon
import meanings
from bopomofo import to_bopomofo


# chars.tw_flags, shared with CharInfo. Zero selects the existing Unihan data.
MOE, VARIANT, CEDICT, DIFFERENT_FIRST = 1, 2, 3, 4
PROFILE = "moe-cedict-v1"
REDIRECT = re.compile(r"「(.)」的異體字。?")
NUMBERED = re.compile(r"[a-zA-ZüÜ:]+[1-5]")


def transcribe(numbered):
    """Never publish a partial reading or guess at Latin letters."""
    syllables = NUMBERED.findall(numbered)
    if "".join(syllables) != numbered.replace(" ", ""):
        return ""
    out = []
    for token in syllables:
        if token == "r5" and out:
            out[-1] += "ㄦ"
            continue
        result = to_bopomofo(token)
        if not result:
            return ""
        out.append(result)
    return " ".join(out)


def moe_words(wanted):
    """Preserve the entire original reading, including tone and erhua marks."""
    import openpyxl
    wb = openpyxl.load_workbook(meanings._xlsx_path(), read_only=True)
    results = collections.defaultdict(list)
    try:
        rows = wb.active.iter_rows(values_only=True)
        header = list(next(rows))
        name, sound, order = (header.index(h) for h in ("字詞名", "注音一式", "多音排序"))
        for row in rows:
            if row[name] in wanted and row[sound]:
                results[row[name]].append((int(row[order] or 0), row[sound]))
    finally:
        wb.close()
    return {w: " / ".join(dict.fromkeys(v for _, v in sorted(values))) for w, values in results.items()}


def word_reading(w, pinyin, moe, cedict):
    if w in moe:
        return moe[w], 0
    # A homograph can have more than one sense. Use the same readings as
    # build_words, including its proper-name filter and two-reading limit.
    entries = cedict.get(w, [])
    selected = ([e for e in entries if not e[3]] or entries)[:2]
    formatted = " / ".join(dict.fromkeys(lexicon.pinyin_marks(e[0]) for e in selected))
    if formatted != pinyin:
        raise ValueError(f"CC-CEDICT version mismatch for {w}: {formatted!r} vs {pinyin!r}")
    values = list(dict.fromkeys(transcribe(e[0]) for e in selected))
    if "" in values or not values:
        return "", 0
    return " / ".join(values), 1


def char_reading(ch, pinyin, original, zh, twf, definitions, cedict):
    """Return an optional override. Keep Unihan's preferred TW reading first
    when MOE also lists it. Never treat an unverified variant as an MOE entry.
    """
    entries = [item.partition(meanings.US) for item in zh.split(meanings.RS) if item]
    sounds = list(dict.fromkeys(b for b, _, _ in entries if b))
    source = MOE
    if sounds:
        first = original.partition(" ")[0]
        if first in sounds:
            sounds.remove(first)
            sounds.insert(0, first)
        elif first and any(not b for b, _, _ in entries):
            # 台 / 听 etc. have unrelated readings AND an unvoiced redirect.
            # Do not replace tái / tīng with place names or archaic readings.
            return None
    elif not original:
        if len(entries) == 1 and (target := REDIRECT.fullmatch(entries[0][2])):
            if twf == ord(target[1]) and twf != ord(ch):
                parent = definitions.get(twf, "")
                sounds = list(dict.fromkeys(b for entry in parent.split(meanings.RS)
                                           if (b := entry.partition(meanings.US)[0])))
                source = VARIANT
        # Single characters with CC-CEDICT pinyin but no Unihan or MOE
        # reading, including contracted units 兙 shi2ke4 and 瓧 shi2wa3.
        if not sounds and ch != "□":  # CC-CEDICT's placeholder for unwritten forms
            # A space separates alternative readings on a character card.
            # Keep every syllable of a contracted unit together in practice.
            sounds = list(dict.fromkeys(b.replace(" ", "") for e in cedict.get(ch, [])
                                         if (b := transcribe(e[0]))))
            source = CEDICT
    if not sounds:
        return None
    if pinyin and sounds[0] != to_bopomofo(pinyin.partition(" ")[0]):
        source |= DIFFERENT_FIRST
    return " ".join(sounds), source


def counts(db):
    count = lambda sql: db.execute("SELECT COUNT(*) FROM " + sql).fetchone()[0]
    return {
        "bpmf_chars": count("chars WHERE COALESCE(tw_bpmf,bpmf)<>''"),
        "bpmf_added_chars": count("chars WHERE COALESCE(bpmf,'')='' AND tw_bpmf<>''"),
        "bpmf_moe_chars": count("chars WHERE (tw_flags&3)=1"),
        "bpmf_variant_chars": count("chars WHERE (tw_flags&3)=2"),
        "bpmf_cedict_chars": count("chars WHERE (tw_flags&3)=3"),
        "bpmf_moe_words": count("words WHERE bpmf<>'' AND bpmf_converted=0"),
        "bpmf_converted_words": count("words WHERE bpmf<>'' AND bpmf_converted=1"),
    }


def verify(db):
    metadata = dict(db.execute("SELECT k,v FROM meta"))
    stats = counts(db)
    if metadata.get("bpmf_profile") != PROFILE or any(metadata.get(k) != str(v) for k, v in stats.items()):
        raise ValueError("Incorrect Taiwan reading metadata")
    if db.execute("""
        SELECT 1 FROM chars WHERE
            (py<>'' AND COALESCE(tw_bpmf,bpmf,'')='') OR
            (tw_bpmf IS NULL) <> (tw_flags IS NULL) OR
            tw_bpmf='' OR tw_flags NOT IN (1,2,3,5,6,7)
        LIMIT 1
    """).fetchone():
        raise ValueError("Missing or unlabelled character reading")
    # The original MOE fields make this check possible even on release systems
    # that do not have the source workbook or the spreadsheet reader installed.
    definitions = dict(db.execute("SELECT cp,zh FROM chars WHERE zh<>''"))
    for cp, py, b, twf, text, flags in db.execute(
            "SELECT cp,py,bpmf,twf,tw_bpmf,tw_flags FROM chars WHERE tw_flags IS NOT NULL"):
        if not re.fullmatch(r"[˙ˊˇˋㄅ-ㄯ ]+", text):
            raise ValueError(f"Malformed character reading U+{cp:04X}")
        if (flags & 3) == CEDICT:
            if b or flags != CEDICT:
                raise ValueError(f"Invalid CC-CEDICT fallback U+{cp:04X}")
            continue
        expected = char_reading(chr(cp), py or "", b or "", definitions.get(cp, ""), twf, definitions, {})
        if expected != (text, flags):
            raise ValueError(f"MOE reading/source mismatch U+{cp:04X}")
    for w, b, converted in db.execute("SELECT w,bpmf,bpmf_converted FROM words"):
        if converted not in (0, 1) or (not b and (converted or not re.search('[A-Za-z]', w))):
            raise ValueError(f"Missing or unlabelled word reading for {w}")
        if b and not re.fullmatch(r"[˙ˊˇˋㄅ-ㄯ\s]+(?: / [˙ˊˇˋㄅ-ㄯ\s]+)*", b):
            raise ValueError(f"Malformed word reading for {w}")
    return stats


def install(db):
    """Idempotent v11 → v12 supplement, independent of the original py/bpmf checks."""
    rows = db.execute("SELECT cp,py,bpmf,zh,twf FROM chars ORDER BY cp").fetchall()
    definitions = {cp: zh for cp, _, _, zh, _ in rows if zh}
    words = dict(db.execute("SELECT w,py FROM words ORDER BY w"))
    moe = moe_words(words)
    cc_chars, cc_words = lexicon.load_cedict(progress=None)
    chars = []
    for cp, py, b, zh, twf in rows:
        override = char_reading(chr(cp), py or "", b or "", zh or "", twf, definitions, cc_chars)
        if override:
            chars.append((*override, cp))
    readings = [(*word_reading(w, py, moe, cc_words), w) for w, py in words.items()]
    with db:
        for table, columns in {
            "chars": ("tw_bpmf TEXT", "tw_flags INTEGER"),
            "words": ("bpmf TEXT", "bpmf_converted INTEGER")
        }.items():
            existing = {r[1] for r in db.execute(f"PRAGMA table_info({table})")}
            for decl in columns:
                if decl.split()[0] not in existing:
                    db.execute(f"ALTER TABLE {table} ADD COLUMN {decl}")
        db.execute("UPDATE chars SET tw_bpmf=NULL,tw_flags=NULL WHERE tw_flags IS NOT NULL")
        db.executemany("UPDATE chars SET tw_bpmf=?,tw_flags=? WHERE cp=?", chars)
        db.executemany("UPDATE words SET bpmf=?,bpmf_converted=? WHERE w=?", readings)
        stats = counts(db)
        db.executemany("INSERT OR REPLACE INTO meta(k,v) VALUES(?,?)",
                       [(k, str(v)) for k, v in stats.items()] + [("bpmf_profile", PROFILE)])
        verify(db)
    db.execute("VACUUM")
    return stats
