# -*- coding: utf-8 -*-
"""核對碼表入面嘅讀音，睇同官方資料對唔對得返。

改完讀音（`patch_readings.py` 或者 `build_db.py`）之後行一次，或者 Unihan 出咗
新版本重新 build 之後行一次。查五樣嘢：

  1. **格式**      粵拼 `[a-z]+[1-6]`、拼音轉得到注音、注音淨係注音符號加調號。
  2. **對得返官方** 標咗「字典」來源嘅字，粵拼／拼音要同 Unihan 抽返出嚟嗰個一模一樣；
                    官方有音就唔可以走去用推導音。
  3. **拼音轉寫**  原欄 bpmf 要等於「台灣序」拼音轉出嚟嘅結果（見 `readings.mandarin_tw`），
                    輕聲個「˙」要喺前面（教育部寫法）。
  4. **分歧旗**    `rsrc` bit 8 要同「注音次序係咪同拼音唔同」對得上。
  5. **來源標記**  有音就要有來源、冇音就唔可以有來源。

用法：python3 tools/verify_readings.py [碼表路徑]
      預設讀 app/src/main/assets/cangjie.dbz（`.dbz` 會自動解壓）。
      一句問題都冇先返 0，有問題返 1。
"""
import collections
import gzip
import os
import re
import shutil
import sqlite3
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import readings
from bopomofo import line_to_bopomofo, to_bopomofo

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT = os.path.join(ROOT, 'app', 'src', 'main', 'assets', 'cangjie.dbz')

JP_RE = re.compile(r'^[a-z]+[1-6]$')
# 注音符號 U+3105–U+312F；輕聲個點喺前面，其餘調號喺後面
# 一個讀音可以係幾個音節連寫：Unihan 18 起「瓲」寫 túnwǎ（同 bopomofo.py 處理「浬 hǎilǐ」一樣，
# 逐個音節各自帶調再連埋），所以容許一串音節，唔係淨係一個。
BPMF_RE = re.compile(r'^(˙?[ㄅ-ㄯ]+[ˊˇˋ]?)+$')


def open_db(path):
    """`.dbz` 解到暫存檔再開；直接係 `.db` 就照開。回傳 (連線, 要清嘅暫存目錄)。"""
    if not path.endswith('.dbz'):
        return sqlite3.connect(path), None
    tmpdir = tempfile.mkdtemp(prefix='cjverify')
    raw = os.path.join(tmpdir, 'cangjie.db')
    with gzip.open(path, 'rb') as f, open(raw, 'wb') as o:
        shutil.copyfileobj(f, o)
    return sqlite3.connect(raw), tmpdir


def source_unihan(uni, u, cp, src_py):
    """異體字借音嗰啲，兩地分歧嘅資料喺本字度，要跟返本字嗰版 Unihan。"""
    if src_py != readings.SRC_VARIANT:
        return u
    for v in readings.variants_of(u, cp):
        if uni.get(v, {}).get('kMandarin'):
            return uni[v]
    return u


def check(path=DEFAULT, verbose=True):
    db, tmpdir = open_db(path)
    try:
        rows = db.execute('SELECT cp,jp,py,bpmf,rsrc FROM chars').fetchall()
        # v12 keeps the older Unihan columns intact for the checks below.
        # Its displayed Taiwan readings are independently sourced and verified.
        if 'tw_bpmf' in {r[1] for r in db.execute('PRAGMA table_info(chars)')}:
            from taiwan_readings import verify
            summary = verify(db)
            if verbose:
                print('台灣注音：', summary)
    finally:
        db.close()
        if tmpdir:
            shutil.rmtree(tmpdir)
    uni = readings.load_unihan()
    bad = collections.defaultdict(list)
    stat = collections.Counter()

    for cp, jp, py, bpmf, rsrc in rows:
        jp, py, bpmf, rsrc = jp or '', py or '', bpmf or '', rsrc or 0
        sjp, spy, tw = rsrc & 15, (rsrc >> 4) & 15, (rsrc >> 8) & 1
        u = uni.get(cp, {})
        stat['粵拼來源 %d' % sjp] += 1
        stat['拼音來源 %d' % spy] += 1
        stat['兩地分歧'] += tw

        # 1. 格式
        if any(not JP_RE.match(t) for t in jp.split()):
            bad['粵拼格式唔啱'].append((cp, jp))
        if any(not to_bopomofo(t) for t in py.split()):
            bad['拼音格式唔啱'].append((cp, py))
        for t in bpmf.split():
            if not BPMF_RE.match(t):
                bad['注音格式唔啱'].append((cp, bpmf))
                break
            if '˙' in t and not t.startswith('˙'):
                bad['輕聲個點唔喺前面'].append((cp, bpmf))
                break

        # 2. 注音 = 台灣序拼音轉出
        src_u = source_unihan(uni, u, cp, spy)
        tw_order = readings.mandarin_tw(src_u, py.split())
        want = line_to_bopomofo(' '.join(tw_order))
        if want != bpmf:
            bad['注音同台灣序對唔上'].append((cp, py, bpmf, want))
        if bool(py) != bool(bpmf):
            bad['拼音注音一有一冇'].append((cp, py, bpmf))
        if py and len(py.split()) != len(bpmf.split()):
            bad['注音拼音數目唔同'].append((cp, py, bpmf))

        # 3. 兩地分歧旗
        want_tw = 1 if tw_order != py.split() else 0
        if want_tw != tw:
            bad['分歧旗標錯'].append((cp, py, tw, want_tw))
        if tw and len(src_u.get('kMandarin', '').split()) < 2:
            bad['標分歧但官方得一個音'].append((cp, py, spy))

        # 4. 字典音要對得返官方
        dm, dc = readings.dict_mandarin(u), readings.dict_cantonese(u)
        if spy == readings.SRC_DICT and py.split() != dm[:2]:
            bad['拼音同官方唔同'].append((cp, py, ' '.join(dm[:2])))
        if sjp == readings.SRC_DICT and jp.split() != dc[:3]:
            bad['粵拼同官方唔同'].append((cp, jp, ' '.join(dc[:3])))
        if dm and spy != readings.SRC_DICT:
            bad['官方有拼音但冇用'].append((cp, py, spy))
        if dc and sjp != readings.SRC_DICT:
            bad['官方有粵音但冇用'].append((cp, jp, sjp))

        # 5. 來源標記
        if bool(py) != (spy != readings.SRC_NONE):
            bad['拼音同來源標記唔一致'].append((cp, py, spy))
        if bool(jp) != (sjp != readings.SRC_NONE):
            bad['粵拼同來源標記唔一致'].append((cp, jp, sjp))

    if verbose:
        print('%s：%d 字' % (path, len(rows)))
        print('  ' + '、'.join('%s %d' % kv for kv in sorted(stat.items())))
        if not bad:
            print('冇問題。')
        for k, v in sorted(bad.items(), key=lambda x: -len(x[1])):
            print('%s：%d' % (k, len(v)))
            for item in v[:5]:
                print('    U+%04X %s %s' % (item[0], chr(item[0]), item[1:]))
    return bad


if __name__ == '__main__':
    sys.exit(1 if check(sys.argv[1] if len(sys.argv) > 1 else DEFAULT) else 0)
