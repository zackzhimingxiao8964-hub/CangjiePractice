# -*- coding: utf-8 -*-
"""Build the prebuilt Cangjie SQLite database shipped in app assets."""
import re, os, sys, sqlite3, gzip, collections

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from build_split import load_ids, generated_splits, split_records, SPLIT_PROFILE
from blocks import is_han, block_of
import readings
import cangjie_aliases

D = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'data') + os.sep
WORK = os.environ.get("CJ_DB_WORKDIR", os.path.join(D, "staging"))
os.makedirs(WORK, exist_ok=True)
OUT = os.path.join(WORK, "cangjie.db")

# ---------- 1. Cangjie tables ----------
# Same pinned inputs as the v11 upgrade. Legacy Big5 aliases are added after
# aligning teaching splits, so they never become the preferred shape code.
import code_tables
tables = code_tables.load()
cj3, cj5 = tables[3], tables[5]

# ---------- 2. Unihan ----------
uni = collections.defaultdict(dict)
WANT = {'kCantonese', 'kMandarin', 'kDefinition', 'kTotalStrokes', 'kRSUnicode',
        'kGradeLevel', 'kBigFive', 'kGB0', 'kGB1', 'kTGH', 'kUnihanCore2020',
        'kHKGlyph', 'kIRG_HSource', 'kCangjie', 'kIICore', 'kHanyuPinlu',
        'kTraditionalVariant', 'kSimplifiedVariant', 'kFrequency'}
WANT |= set(readings.READING_FIELDS)   # 讀音補全仲要用埋異體字同其他字典嘅音
for fn in ('Unihan_Readings.txt', 'Unihan_DictionaryLikeData.txt',
           'Unihan_IRGSources.txt', 'Unihan_OtherMappings.txt', 'Unihan_Variants.txt'):
    for ln in open(D + 'unihan/' + fn, encoding='utf-8'):
        if ln.startswith('#') or '\t' not in ln:
            continue
        u, f, v = ln.rstrip('\n').split('\t', 2)
        if f in WANT:
            uni[int(u[2:], 16)][f] = v

RADICALS = ("一丨丶丿乙亅二亠人儿入八冂冖冫几凵刀力勹匕匚匸十卜卩厂厶又口囗土士夂夊夕大女子宀寸小尢尸屮山巛工己巾干幺广廴廾弋弓彐彡彳"
            "心戈戶手支攴文斗斤方无日曰月木欠止歹殳毋比毛氏气水火爪父爻爿片牙牛犬玄玉瓜瓦甘生用田疋疒癶白皮皿目矛矢石示禸禾穴立"
            "竹米糸缶网羊羽老而耒耳聿肉臣自至臼舌舛舟艮色艸虍虫血行衣襾"
            "見角言谷豆豕豸貝赤走足身車辛辰辵邑酉釆里"
            "金長門阜隶隹雨青非"
            "面革韋韭音頁風飛食首香"
            "馬骨高髟鬥鬯鬲鬼"
            "魚鳥鹵鹿麥麻"
            "黃黍黑黹"
            "黽鼎鼓鼠"
            "鼻齊"
            "齒"
            "龍龜"
            "龠")
assert len(RADICALS) == 214, len(RADICALS)


F_BIG5C, F_BIG5S, F_HK, F_GB, F_TGH, F_CORE, F_HKGLYPH, F_TRAD, F_SIMP = (1, 2, 4, 8, 16, 32, 64, 128, 256)

rows = []
allch = set(cj5) | set(cj3)
for ch in allch:
    cp = ord(ch)
    u = uni.get(cp, {})
    c5 = cj5.get(ch, ())
    c3 = cj3.get(ch, ())

    flags = 0
    b5 = u.get('kBigFive')
    if b5:
        v = int(re.sub(r'[^0-9A-Fa-f]', '', b5.split()[0]), 16)
        flags |= F_BIG5C if v <= 0xC67E else F_BIG5S
    if u.get('kIRG_HSource'): flags |= F_HK
    if u.get('kGB0'): flags |= F_GB
    if u.get('kTGH'): flags |= F_TGH
    if u.get('kUnihanCore2020'): flags |= F_CORE
    if u.get('kHKGlyph'): flags |= F_HKGLYPH
    if u.get('kSimplifiedVariant'): flags |= F_TRAD
    if u.get('kTraditionalVariant'): flags |= F_SIMP

    grade = int(u['kGradeLevel']) if u.get('kGradeLevel') else 0
    blk = block_of(cp)
    # tier 0 = 唔係漢字（部首、筆畫、假名、注音、希臘字母、標點…）。碼表照收、查得到，
    # 但所有練習範圍都由 tier 1 起計，所以唔會出題。
    if not is_han(cp): tier = 0
    elif grade in (1, 2):   tier = 1
    elif grade in (3, 4): tier = 2
    elif grade in (5, 6): tier = 3
    elif flags & F_BIG5C: tier = 4
    elif flags & F_BIG5S: tier = 5
    elif (flags & (F_HK | F_CORE | F_GB | F_TGH)): tier = 6
    elif blk == 'URO':    tier = 7
    elif blk in ('ExtA', 'Compat', 'CompatSupp'): tier = 8
    else:                 tier = 9

    # rank: smaller == more common
    if u.get('kHanyuPinlu'):
        try:
            fr = max(int(x) for x in re.findall(r'\((\d+)\)', u['kHanyuPinlu']))
        except ValueError:
            fr = 0
    else:
        fr = 0
    # tier 0 冇常用度可言，排喺最後（字典按 rank 排序嗰陣唔好搶咗漢字位）
    rank = ((tier or 10) * 1000000) - min(fr, 900000) + (cp % 1000)

    df = u.get('kDefinition', '')
    if len(df) > 110: df = df[:107] + '...'
    sk = 0
    if u.get('kTotalStrokes'):
        sk = int(u['kTotalStrokes'].split()[0])
    rad = 0
    if u.get('kRSUnicode'):
        m = re.match(r"(\d+)'*\.(-?\d+)", u['kRSUnicode'].split()[0])
        if m: rad = int(m.group(1))
    rows.append([cp, ' '.join(c3), ' '.join(c5), c3[0] if c3 else '', c5[0] if c5 else '',
                 sk, rad, '', '', df, tier, flags, rank, blk, '', 0])

rows.sort()
print('rows', len(rows))
print('tier histogram', sorted(collections.Counter(r[10] for r in rows).items()))

# ---------- 2b. 讀音：字典 + 異體字 + 聲旁推導 ----------
# Unihan 得四萬幾個字有普通話音、三萬個有粵音，碼表十萬個字一大半係空白，
# 所以罕用字要靠異體同聲旁補（見 readings.py）；注音由拼音轉，兩地音有分歧跟台灣審定音。
ids = load_ids([D + 'ids.txt', D + 'ids-ext-cdef.txt'])   # 拆碼嗰步下面再用一次
rd = readings.complete([r[0] for r in rows], uni=uni, ids=ids)
for r in rows:
    jp, sjp, py, spy, bpmf, twdiff = rd[r[0]]
    r[7], r[8], r[14] = jp, py, bpmf
    # 低 4 bit 粵拼來源、bit 4–7 拼音來源、bit 8 兩地讀音有分歧（注音跟台灣音）
    r[15] = (twdiff << 8) | (spy << 4) | sjp
print('有粵拼 %d、有拼音 %d、有注音 %d'
      % (sum(1 for r in rows if r[7]), sum(1 for r in rows if r[8]),
         sum(1 for r in rows if r[14])))

if os.path.exists(OUT): os.remove(OUT)
db = sqlite3.connect(OUT)
db.executescript('''
PRAGMA page_size=4096;
CREATE TABLE chars(
  cp INTEGER PRIMARY KEY, cj3 TEXT, cj5 TEXT, p3 TEXT, p5 TEXT,
  sk INTEGER, rad INTEGER, jp TEXT, py TEXT, df TEXT,
  tier INTEGER, flags INTEGER, rank INTEGER, blk TEXT,
  bpmf TEXT, rsrc INTEGER);
CREATE TABLE codes(gen INTEGER, code TEXT, cp INTEGER, pri INTEGER);
CREATE TABLE meta(k TEXT PRIMARY KEY, v TEXT);
''')
db.executemany('INSERT INTO chars VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)', rows)
cd = []
for r in rows:
    cp = r[0]
    for i, c in enumerate(r[1].split()):
        if c: cd.append((3, c, cp, 1 if i == 0 else 0))
    for i, c in enumerate(r[2].split()):
        if c: cd.append((5, c, cp, 1 if i == 0 else 0))
db.executemany('INSERT INTO codes VALUES(?,?,?,?)', cd)
print('code rows', len(cd))

# ---------- 3. 逐字拆碼 ----------
sp = generated_splits(rows, ids, verbose=True)
sp_rows = list(split_records(sp))
db.executescript('''
CREATE TABLE split(cp INTEGER, gen INTEGER, op TEXT, code TEXT, parts TEXT, PRIMARY KEY(cp, gen));
''')
db.executemany('INSERT INTO split VALUES(?,?,?,?,?)', sp_rows)
print('split rows', len(sp_rows))
db.executescript('''
CREATE INDEX ix_codes ON codes(gen, code);
CREATE INDEX ix_tier ON chars(tier, rank);
CREATE INDEX ix_rank ON chars(rank);
''')
db.executemany('INSERT INTO meta VALUES(?,?)', [
    ('version', '5'),
    ('chars', str(len(rows))),
    ('cj3_chars', str(sum(1 for r in rows if r[1]))),
    ('cj5_chars', str(sum(1 for r in rows if r[2]))),
    ('src_cj5', 'Jackchows/Cangjie5'),
    ('src_cj3', 'Arthurmcarthur/Cangjie3-Plus'),
    ('src_meta', 'Unicode Unihan'),
    ('src_ids', 'CHISE / CJKVI IDS'),
    ('jp_chars', str(sum(1 for r in rows if r[7]))),
    ('py_chars', str(sum(1 for r in rows if r[8]))),
    ('bpmf_chars', str(sum(1 for r in rows if r[14]))),
    ('split_profile', SPLIT_PROFILE),
    ('split3', str(len(sp[3]))),
    ('split5', str(len(sp[5]))),
    ('radicals', RADICALS),
])
# Compatibility codes are accepted for typing and lookup. Compute teaching
# splits first so these legacy input aliases do not affect decomposition.
cangjie_aliases.apply(db)
db.commit()
db.execute('VACUUM')
db.close()
sz = os.path.getsize(OUT)
print('db size %.1f MB' % (sz / 1048576))
with open(OUT, 'rb') as f, gzip.open(OUT + '.gz', 'wb', compresslevel=9) as g:
    g.writelines(f)
print('gz size %.1f MB' % (os.path.getsize(OUT + '.gz') / 1048576))
