# -*- coding: utf-8 -*-
"""將中文釋義（meanings.py）套落已經起好嘅碼表，唔使成個 build 過。

做三件事：
  1. chars 加 `zh` 一欄（教育部《重編國語辭典修訂本》嘅單字釋義，原文照搬）。
  2. meta 記低有幾多字有中文釋義，同埋出處（設定頁會顯示，授權要求標示姓名）。
  3. 碼表版本推上 v6 —— App 見到新版本就會重新解壓，唔會用返舊檔。

用法：python3 tools/patch_meanings.py
      讀 tools/data/staging/cangjie.db.gz，改完寫返落去。
"""
import gzip
import os
import shutil
import sqlite3
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import meanings

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
WORK = os.environ.get("CJ_DB_WORKDIR", os.path.join(ROOT, "tools", "data", "staging"))
ASSET = os.path.join(WORK, "cangjie.db.gz")

#: 加咗中文釋義，所以碼表版本要跳；同 data/CangjieDb.kt 個 FILE 一齊改
DB_VERSION = '6'

zh = meanings.load(progress=print)

tmpdir = tempfile.mkdtemp(prefix='cjmean')
raw = os.path.join(tmpdir, 'cangjie.db')
with gzip.open(ASSET, 'rb') as f, open(raw, 'wb') as o:
    shutil.copyfileobj(f, o)
print('解開 %.1f MB' % (os.path.getsize(raw) / 1048576))

db = sqlite3.connect(raw)
have = {r[1] for r in db.execute('PRAGMA table_info(chars)')}
if 'zh' not in have:
    db.execute('ALTER TABLE chars ADD COLUMN zh TEXT')
else:
    db.execute("UPDATE chars SET zh=NULL")

known = {r[0] for r in db.execute('SELECT cp FROM chars')}
hit = [(v, cp) for cp, v in zh.items() if cp in known]
db.executemany('UPDATE chars SET zh=? WHERE cp=?', hit)

db.executemany('INSERT OR REPLACE INTO meta VALUES(?,?)', [
    ('version', DB_VERSION),
    ('zh_chars', str(db.execute("SELECT COUNT(*) FROM chars WHERE zh IS NOT NULL AND zh<>''")
                     .fetchone()[0])),
    ('zh_source', meanings.SOURCE),
])
db.commit()

en = db.execute("SELECT COUNT(*) FROM chars WHERE df IS NOT NULL AND df<>''").fetchone()[0]
print('教育部收 %d 個單字，其中 %d 個喺碼表度（碼表外嘅 %d 個唔要）'
      % (len(zh), len(hit), len(zh) - len(hit)))
print('中文釋義 %d 字、英文釋義（Unihan）%d 字' % (len(hit), en))
db.execute('VACUUM')
db.close()

with open(raw, 'rb') as f, gzip.open(ASSET, 'wb', compresslevel=9) as g:
    shutil.copyfileobj(f, g)
print('寫返 %s：%.1f MB' % (ASSET, os.path.getsize(ASSET) / 1048576))
shutil.rmtree(tmpdir)
