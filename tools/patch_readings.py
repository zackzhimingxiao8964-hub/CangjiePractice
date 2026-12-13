# -*- coding: utf-8 -*-
"""將補齊咗嘅讀音（readings.py）套返落已經起好嘅碼表，唔使成個重新 build。

做三件事：
  1. chars 加 `bpmf`（台灣注音）同 `rsrc`（讀音邊度嚟）兩欄。
  2. 粵拼、拼音重新填一次 —— 字典冇音嘅罕用字，用異體字同聲旁補返。
  3. 注音由拼音轉（Unihan 冇注音欄，見 bopomofo.py），兩地讀音有分歧就跟台灣審定音。

用法：python3 tools/patch_readings.py
      讀 tools/data/staging/cangjie.db.gz，改完寫返落去。
"""
import gzip
import os
import shutil
import sqlite3
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import readings

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WORK = os.environ.get("CJ_DB_WORKDIR", os.path.join(ROOT, "tools", "data", "staging"))
ASSET = os.path.join(WORK, "cangjie.db.gz")

tmpdir = tempfile.mkdtemp(prefix='cjread')
raw = os.path.join(tmpdir, 'cangjie.db')
with gzip.open(ASSET, 'rb') as f, open(raw, 'wb') as o:
    shutil.copyfileobj(f, o)
print('解開 %.1f MB' % (os.path.getsize(raw) / 1048576))

db = sqlite3.connect(raw)
have = {r[1] for r in db.execute('PRAGMA table_info(chars)')}
if 'bpmf' not in have:
    db.execute('ALTER TABLE chars ADD COLUMN bpmf TEXT')
if 'rsrc' not in have:
    db.execute('ALTER TABLE chars ADD COLUMN rsrc INTEGER')

cps = [r[0] for r in db.execute('SELECT cp FROM chars')]
before = db.execute("SELECT SUM(jp<>''), SUM(py<>'') FROM chars").fetchone()
rd = readings.complete(cps)

# rsrc：低 4 bit 粵拼來源、bit 4–7 拼音來源、bit 8 兩地讀音有分歧（注音跟台灣音）
db.executemany('UPDATE chars SET jp=?, py=?, bpmf=?, rsrc=? WHERE cp=?',
               [(v[0], v[2], v[4], (v[5] << 8) | (v[3] << 4) | v[1], cp)
                for cp, v in rd.items()])
db.execute("UPDATE meta SET v='5' WHERE k='version'")
db.executemany('INSERT OR REPLACE INTO meta VALUES(?,?)', [
    ('jp_chars', str(db.execute("SELECT COUNT(*) FROM chars WHERE jp<>''").fetchone()[0])),
    ('py_chars', str(db.execute("SELECT COUNT(*) FROM chars WHERE py<>''").fetchone()[0])),
    ('bpmf_chars', str(db.execute("SELECT COUNT(*) FROM chars WHERE bpmf<>''").fetchone()[0])),
])
db.commit()

print('  兩地讀音有分歧（注音跟台灣音）：%d 字'
      % db.execute('SELECT COUNT(*) FROM chars WHERE (rsrc>>8)&1').fetchone()[0])
after = db.execute("SELECT SUM(jp<>''), SUM(py<>''), SUM(bpmf<>'') FROM chars").fetchone()
print('粵拼 %d → %d，拼音 %d → %d，注音 0 → %d'
      % (before[0], after[0], before[1], after[1], after[2]))
for lbl, sh in (('粵拼', 0), ('拼音', 4)):
    hist = db.execute('SELECT (rsrc>>%d)&15 AS s, COUNT(*) FROM chars GROUP BY s ORDER BY s' % sh).fetchall()
    print('  %s來源：%s' % (lbl, '、'.join(
        '%s %d' % (('冇', '字典', '異體字', '聲旁', '存疑')[s], n) for s, n in hist if s < 5)))
db.execute('VACUUM')
db.close()

with open(raw, 'rb') as f, gzip.open(ASSET, 'wb', compresslevel=9) as g:
    shutil.copyfileobj(f, g)
print('寫返 %s：%.1f MB' % (ASSET, os.path.getsize(ASSET) / 1048576))
shutil.rmtree(tmpdir)
