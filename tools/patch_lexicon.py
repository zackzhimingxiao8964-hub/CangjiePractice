# -*- coding: utf-8 -*-
"""加入英語釋義、詞語同港台慣用字形。字庫 v8 只係暫存格式。

由 rebuild_dictionary.py 統一執行，先用教育部釋義辨認台灣慣用字，
再由 commercial_data.py 核對來源同發佈版格式。保留 yue 空欄兼容舊版。
"""
import gzip
import os
import shutil
import sqlite3
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import lexicon

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WORK = os.environ.get("CJ_DB_WORKDIR", os.path.join(ROOT, "tools", "data", "staging"))
ASSET = os.path.join(WORK, "cangjie.db.gz")

# v7：詞語、英文、粵典、港台字形。v8：Unicode 18.0（Unihan 18、補 U+2B81E）。
DB_VERSION = '8'


def unicode_version():
    """tools/data/unihan 嗰份 Unihan 係邊個 Unicode 版本（檔頭寫住 `# Unicode Version 18.0.0`）。"""
    path = os.path.join(ROOT, 'tools', 'data', 'unihan', 'Unihan_Readings.txt')
    with open(path, encoding='utf-8') as f:
        for ln in f:
            if ln.startswith('# Unicode Version'):
                return ln.split()[-1]
            if not ln.startswith('#'):
                break
    return ''

tmpdir = tempfile.mkdtemp(prefix='cjlex')
raw = os.path.join(tmpdir, 'cangjie.db')
with gzip.open(ASSET, 'rb') as f, open(raw, 'wb') as o:
    shutil.copyfileobj(f, o)
print('解開 %.1f MB' % (os.path.getsize(raw) / 1048576))

db = sqlite3.connect(raw)
cols = {r[1] for r in db.execute('PRAGMA table_info(chars)')}
if 'zh' not in cols:
    raise SystemExit('碼表未有中文釋義（zh），先行 python3 tools/patch_meanings.py')
for c, t in (('en', 'TEXT'), ('yue', 'TEXT'), ('hkf', 'INTEGER'), ('twf', 'INTEGER')):
    if c not in cols:
        db.execute('ALTER TABLE chars ADD COLUMN %s %s' % (c, t))
db.execute('UPDATE chars SET en=NULL, yue=NULL, hkf=0, twf=0')

rows = db.execute('SELECT cp, tier, zh FROM chars').fetchall()
known = {chr(cp) for cp, tier, _ in rows if tier > 0}
moe = {chr(cp): lexicon.moe_standard(zh or '') for cp, _, zh in rows}
pinyin = {chr(cp): (py or '').lower() for cp, py in db.execute('SELECT cp, py FROM chars')}

# ---- 單字：CC-CEDICT
ced_chars, ced_words = lexicon.load_cedict()
db.executemany('UPDATE chars SET en=? WHERE cp=?',
               [(lexicon.pack_cedict_char(v, pinyin.get(c, '')), ord(c)) for c, v in ced_chars.items()])

# ---- 港台字形標準
hk, tw = lexicon.standards([chr(cp) for cp, _, _ in rows], moe)
db.executemany('UPDATE chars SET hkf=? WHERE cp=?', [(ord(v), ord(c)) for c, v in hk.items()])
db.executemany('UPDATE chars SET twf=? WHERE cp=?', [(ord(v), ord(c)) for c, v in tw.items()])

# ---- 詞語
words, links = lexicon.build_words(
    known, {}, ced_words, lexicon.load_canto(),
    lexicon.load_subtlex(), lexicon.load_hkfreq())
db.executescript('''
DROP TABLE IF EXISTS words;
DROP TABLE IF EXISTS cw;
CREATE TABLE words(w TEXT PRIMARY KEY, jp TEXT, py TEXT, en TEXT, yue TEXT, hen TEXT, src INTEGER);
CREATE TABLE cw(cp INTEGER, r INTEGER, w TEXT, PRIMARY KEY(cp, r)) WITHOUT ROWID;
''')
db.executemany('INSERT INTO words VALUES(?,?,?,?,?,?,?)',
               [(w, i['jp'], i['py'], i['en'], i['yue'], i['hen'], i['src']) for w, i in words.items()])
db.executemany('INSERT INTO cw VALUES(?,?,?)',
               [(ord(c), r, w) for c, ws in links.items() for r, w in enumerate(ws)])


def count(sql):
    return str(db.execute(sql).fetchone()[0])


db.executemany('INSERT OR REPLACE INTO meta VALUES(?,?)', [
    ('version', DB_VERSION),
    ('unicode', unicode_version()),
    ('en_chars', count("SELECT COUNT(*) FROM chars WHERE en IS NOT NULL AND en<>''")),
    ('yue_chars', count("SELECT COUNT(*) FROM chars WHERE yue IS NOT NULL AND yue<>''")),
    ('df_or_en_chars', count("SELECT COUNT(*) FROM chars WHERE tier>0 AND "
                             "((df IS NOT NULL AND df<>'') OR (en IS NOT NULL AND en<>''))")),
    ('word_count', str(len(words))),
    ('word_chars', str(len(links))),
    ('wordshk_words', str(sum(1 for i in words.values() if i['src'] & lexicon.SRC_WORDSHK))),
    ('hk_glyph_chars', count('SELECT COUNT(*) FROM chars WHERE hkf=cp')),
    ('hk_tw_differ', count('SELECT COUNT(*) FROM chars WHERE hkf>0 AND twf>0 AND hkf<>twf')),
])
db.commit()

print('英文（CC-CEDICT）%s 字、粵典粵語釋義 %s 字、英文總覆蓋（Unihan 或 CC-CEDICT）%s 字'
      % (count("SELECT COUNT(*) FROM chars WHERE en<>''"), count("SELECT COUNT(*) FROM chars WHERE yue<>''"),
         count("SELECT COUNT(*) FROM chars WHERE tier>0 AND (df<>'' OR en<>'')")))
print('港台標準：香港 %s 字有標準字形、台灣 %s 字；兩地寫法唔同 %s 字'
      % (count('SELECT COUNT(*) FROM chars WHERE hkf>0'), count('SELECT COUNT(*) FROM chars WHERE twf>0'),
         count('SELECT COUNT(*) FROM chars WHERE hkf>0 AND twf>0 AND hkf<>twf')))
db.execute('VACUUM')
db.close()

with open(raw, 'rb') as f, gzip.open(ASSET, 'wb', compresslevel=9) as g:
    shutil.copyfileobj(f, g)
print('寫返 %s：%.1f MB（未壓縮 %.1f MB）'
      % (ASSET, os.path.getsize(ASSET) / 1048576, os.path.getsize(raw) / 1048576))
shutil.rmtree(tmpdir)
