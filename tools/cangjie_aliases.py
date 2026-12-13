"""Legacy Cangjie 3 input codes from the upstream IME compatibility table."""

SOURCE = (
    "https://github.com/Arthurmcarthur/Cangjie3-Plus/blob/"
    "26a3e71f6328ab3aa0505304803bb8d8092ee785/cj3-special.txt"
)

# The upstream notes identify these two Big5 mappings as intentional
# compatibility additions to cj3-special. Keep the shape-based codes primary.
# https://github.com/Arthurmcarthur/Cangjie3-Plus/blob/master/change_summary.md
ALIASES = (
    ("捏", "qag", "qhxm"),
    ("撐", "qfbh", "qfbq"),
)


def _entries(db):
    for char, primary, alias in ALIASES:
        cp = ord(char)
        row = db.execute("SELECT cj3,p3 FROM chars WHERE cp=?", (cp,)).fetchone()
        if row is None or row[1] != primary or not row[0] or row[0].split()[0] != primary:
            raise ValueError(f"Unexpected Cangjie 3 primary code for {char}")
        codes = row[0].split()
        indexed = db.execute(
            "SELECT pri FROM codes WHERE gen=3 AND code=? AND cp=?", (alias, cp)
        ).fetchall()
        if indexed != [(0,)] * codes.count(alias) or len(indexed) > 1:
            raise ValueError(f"Inconsistent Cangjie 3 alias {char} {alias}")
        yield cp, row[0], alias, bool(indexed)


def apply(db):
    """Append aliases within the caller's transaction; return insertion count."""
    added = 0
    for cp, codes, alias, exists in _entries(db):
        if not exists:
            db.execute("UPDATE chars SET cj3=? WHERE cp=?", (f"{codes} {alias}", cp))
            db.execute("INSERT INTO codes(gen,code,cp,pri) VALUES(3,?,?,0)", (alias, cp))
            added += 1
    db.execute(
        "INSERT INTO meta(k,v) VALUES('src_cj3_aliases',?) "
        "ON CONFLICT(k) DO UPDATE SET v=excluded.v WHERE meta.v<>excluded.v",
        (SOURCE,),
    )
    return added


def verify(db):
    for cp, _, alias, exists in _entries(db):
        if not exists:
            raise ValueError(f"Missing Cangjie 3 alias {chr(cp)} {alias}")
    source = db.execute("SELECT v FROM meta WHERE k='src_cj3_aliases'").fetchone()
    if source != (SOURCE,):
        raise ValueError("Missing Cangjie 3 alias source")
