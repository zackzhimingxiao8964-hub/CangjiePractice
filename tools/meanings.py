# -*- coding: utf-8 -*-
"""中文釋義：由教育部《重編國語辭典修訂本》嘅開放資料抽單字條目出嚟。

來源同授權
---------
中華民國教育部《重編國語辭典修訂本》以「創用 CC 姓名標示－禁止改作 3.0 臺灣」釋出，
資料檔喺教育部國語辭典公眾授權網下載：
    https://language.moe.gov.tw/001/Upload/Files/site_content/M0001/respub/dict_reviseddict_download.html

**禁止改作** 呢一條好緊要：所以呢度抽出嚟嘅 `釋義` 係**原文照搬**，一個字都唔改 ——
唔改寫、唔摘要、唔淨係攞第一條。App 顯示嗰陣就算得兩行位，都係喺畫面度截住尾
（同 CSS 嘅 ellipsis 一樣），儲落資料庫嗰份永遠係完整原文，撳開就睇得返曬。

點解揀呢本
---------
教育部《異體字字典》收字最多（十萬幾），但係到而家都未開放授權；
《重編國語辭典修訂本》係公眾授權、收 11,327 個單字，覆蓋到差唔多成個 Big5 常用字區,
再罕用嘅字就靠 Unihan 嘅英文釋義（本身已經喺碼表度）補返。

輸出格式
-------
`chars.zh` 一欄，多音字每個音一條，緊湊咁排：

    條目 = 注音 + US(\\x1f) + 釋義原文
    多條之間用 RS(\\x1e) 分隔

App 側見 `data/CharMeaning.kt`。
"""
import os

D = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'data') + os.sep

#: 教育部原檔（dict_revised_2015_*.zip 解出嚟嗰個 xlsx）
XLSX_GLOB = 'dict_revised_'

US = '\x1f'   # 注音同釋義之間
RS = '\x1e'   # 條目之間

#: 出處，寫落 meta 表，App 設定頁會顯示
SOURCE = '教育部《重編國語辭典修訂本》（創用 CC 姓名標示－禁止改作 3.0 臺灣）'


def _xlsx_path():
    """搵返 tools/data 入面嗰個教育部 xlsx（唔要「欄位說明」嗰個）。"""
    if not os.path.isdir(D):
        raise SystemExit('搵唔到 tools/data，行 tools/fetch_sources.sh 先')
    cands = [f for f in os.listdir(D)
             if f.startswith(XLSX_GLOB) and f.endswith('.xlsx') and '欄位說明' not in f]
    if not cands:
        raise SystemExit(
            '搵唔到教育部辭典 xlsx。行 tools/fetch_sources.sh，'
            '或者自己喺 language.moe.gov.tw 下載 dict_revised_*.zip 解落 tools/data/')
    return D + sorted(cands)[-1]


def _clean(text):
    """淨係執走 Excel 匯出時嘅殘留控制碼，一個中文字都唔改。

    `_x000D_` 係 openpyxl 對 Excel 入面嗰個 CR 嘅寫法（原檔本身係 CRLF 換行），
    唔係內文；US／RS 兩個分隔符原文唔會出現，保險起見都清走。
    """
    text = text.replace('_x000D_', '')
    text = text.replace('\r\n', '\n').replace('\r', '\n')
    text = text.replace(US, ' ').replace(RS, ' ')
    return text.strip()


def load(progress=None):
    """讀教育部個 xlsx，回 {codepoint: 緊湊字串}。

    多音字（「行」ㄒㄧㄥˊ／ㄏㄤˊ）每個音喺原檔係獨立一行，全部保留，
    照佢個「多音排序」欄排。
    """
    import openpyxl   # 只喺呢度先 import，App 唔關佢事

    path = _xlsx_path()
    if progress:
        progress('讀 %s' % os.path.basename(path))
    wb = openpyxl.load_workbook(path, read_only=True)
    ws = wb.active
    it = ws.iter_rows(values_only=True)
    hdr = list(next(it))

    def col(name):
        try:
            return hdr.index(name)
        except ValueError:
            raise SystemExit('教育部個檔冇「%s」欄，格式可能改咗：%s' % (name, hdr))

    i_name, i_cnt = col('字詞名'), col('字數')
    i_def, i_bpmf, i_ord = col('釋義'), col('注音一式'), col('多音排序')

    by_cp = {}
    rows = 0
    for row in it:
        rows += 1
        if progress and rows % 40000 == 0:
            progress('  … %d 行' % rows)
        if str(row[i_cnt]) != '1':
            continue
        name = (row[i_name] or '').strip()
        # 「字數」數嘅係中文字，Python 一個碼位就係一個 str 字元（擴展區字都係），
        # 所以直接睇長度就得，唔使理代理對
        if len(name) != 1:
            continue
        cp = ord(name)
        text = _clean(row[i_def] or '')
        if not text:
            continue
        bpmf = _clean(row[i_bpmf] or '')
        try:
            order = int(row[i_ord] or 0)
        except (TypeError, ValueError):
            order = 0
        by_cp.setdefault(cp, []).append((order, bpmf, text))

    out = {}
    for cp, entries in by_cp.items():
        entries.sort(key=lambda e: e[0])
        out[cp] = RS.join(bpmf + US + text for _, bpmf, text in entries)
    if progress:
        progress('單字 %d 個，共 %d 條釋義' % (len(out), sum(len(v) for v in by_cp.values())))
    return out
