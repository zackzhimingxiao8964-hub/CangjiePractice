# -*- coding: utf-8 -*-
"""詞語、英文釋義、香港粵語釋義、港台字形標準。

同 meanings.py（教育部中文釋義）一樣，淨係負責讀原始資料、砌成碼表用嘅緊湊格式；
套落 cangjie.dbz 嗰步喺 patch_lexicon.py。

來源同授權（詳細引用格式見 App「資料來源與授權」頁同 README）
------------------------------------------------------------
- 粵典 words.hk —— Lau, Chan, Tse & Chan (2022), LREC 2022 DCLRL 工作坊論文。
  《Non-Commercial Open Data License 1.0》：**淨係「已公開」嗰啲條目受呢個授權**，
  其餘條目版權保留，一律唔要（見 load_wordshk）。發佈要附英文版權告示、免責聲明、
  《特別鳴謝》名單同網站連結，唔可以再授權、唔可以商用。
- CC-CEDICT —— MDBG，CC BY-SA 4.0。英文釋義、詞語、拼音。
- CC-CEDICT Cantonese Readings —— Pleco Software，CC BY-SA 3.0。CC-CEDICT 詞語嘅粵拼。
- SUBTLEX-CH —— Cai & Brysbaert (2010), PLOS ONE 5(6): e10729。
  **淨係用嚟排次序**（邊啲詞常用啲），數字本身唔會入碼表。
- 粵典語料庫詞頻表 —— 公有領域。同上，淨係排序用。
- Unicode Unihan（kHKGlyph = 《常用字字形表》二零零零年修訂本；kSemanticVariant 等異體關係）。
- OpenCC HKVariants／TWVariants（Apache-2.0）—— 港台慣用字形對照。

點解冇用教育局《香港小學學習字詞表》／《中英對照香港學校中文學習基礎字詞》
------------------------------------------------------------------------
教育局網站嘅版權告示寫明「除非獲明確准許或事先書面授權，嚴禁將該等版權作品複製、改編、
分發、散布，或提供予公眾」，下載只可以作個人或者非商業內部用途。包入一個會派出去嘅 App
即係分發，所以冇用。

輸出格式（全部用 US／RS／GS 分隔，同 chars.zh 一樣唔用 JSON）
--------------------------------------------------------------
chars.en  CC-CEDICT 單字：每個讀音一條，`拼音 US 釋義`，條同條之間 RS。
chars.yue 粵典單字：每個義項組一條，`粵拼 US 詞性 US 義項1 US 義項2…`，條之間 RS；
          義項 = `粵語解釋 GS 英文解釋 GS 例句 GS 例句英譯`（冇就留空）。
chars.hkf／twf  香港／台灣標準字形嘅碼位：等於自己即係標準字形，0 即係唔知。
words     詞語：w, jp, py, en（CC-CEDICT）, yue／hen（粵典粵語解釋／英文）, src（bit0 粵典、bit1 CC-CEDICT）
cw        字 → 詞語（每字最多 WORDS_PER_CHAR 個，按常用度排）
"""
import csv
import gzip
import math
import os
import re
import collections

D = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'data') + os.sep

US, RS, GS = '\x1f', '\x1e', '\x1d'

#: 字卡最多列幾多個詞語。十二個已經夠睇出一個字點用，再多就淨係拖大個碼表。
WORDS_PER_CHAR = 12
#: 冇詞頻證據嘅詞，罕用字最少都補到咁多個（好過一個都冇）。
MIN_WORDS = 6
#: 詞語最長幾個字。成語四字；再長多數係專名、熟語，唔適合做例子。
MAX_WORD_LEN = 4

SRC_WORDSHK, SRC_CEDICT = 1, 2

WORDSHK_FILE = 'wordshk-all.csv.gz'
WORDSHK_FREQ = 'wordshk-wordfreq.csv'
CEDICT_FILE = 'cedict_ts.u8'
CANTO_FILE = 'cccedict-canto-readings.txt'
SUBTLEX_FILE = 'SUBTLEX-CH-WF'


def _need(name):
    p = D + name
    if not os.path.exists(p):
        raise SystemExit('搵唔到 tools/data/%s，行 tools/fetch_sources.sh 先' % name)
    return p


# ---------------------------------------------------------------- 拼音

_TONE = {'a': 'āáǎà', 'e': 'ēéěè', 'i': 'īíǐì', 'o': 'ōóǒò', 'u': 'ūúǔù', 'ü': 'ǖǘǚǜ'}


def _mark(syl):
    """`hao3` → `hǎo`、`lu:4` → `lǜ`、`r5`／`de5` → 冇調（輕聲）。"""
    m = re.fullmatch(r'([A-Za-zü:]+)([1-5])', syl)
    if not m:
        return syl.replace('u:', 'ü').replace('U:', 'Ü')
    s, t = m.group(1).replace('u:', 'ü').replace('U:', 'Ü'), int(m.group(2))
    if t == 5:
        return s
    low = s.lower()
    # 標調規則：有 a／e 標佢；ou 標 o；其餘標最後一個元音
    if 'a' in low:
        i = low.index('a')
    elif 'e' in low:
        i = low.index('e')
    elif 'ou' in low:
        i = low.index('o')
    else:
        i = max(low.rfind(v) for v in 'iouü')
        if i < 0:
            return s
    v = low[i]
    mk = _TONE[v][t - 1]
    if s[i].isupper():
        mk = mk.upper()
    return s[:i] + mk + s[i + 1:]


def pinyin_marks(numbered):
    """CC-CEDICT 嘅 `yin2 hang2` → `yínháng`（詞語連寫，同教育部／詞典慣例一樣）。"""
    out = []
    for syl in numbered.split():
        out.append(_mark(syl))
    return ''.join(out) if len(out) > 1 else (out[0] if out else '')


# ---------------------------------------------------------------- 粵典

_LINK = re.compile(r'#([^\s#]+?)(?: |(?=[、，。；：！？」』）)\]，,.;:!?\'"]|$))')
# 例句後面嗰段粵拼：`… (nei5 jiu3 haang4 …)`。字元類一條過，唔好寫成交替 —— 會回溯到天荒地老
_JP_TAIL = re.compile(r'\s*\([A-Za-z0-9 ,.?!\'…\-]+\)\s*$')


def _unlink(s):
    """粵典用 `#詞` 標交叉參考，後面個空格係分隔符。拎走 `#` 同嗰個空格，字一個都唔少。"""
    return _LINK.sub(r'\1', s).replace('#', '').strip()


def _parse_wordshk_content(text):
    """一條粵典條目 → (詞性清單, [(粵語解釋, 英文解釋, 例句, 例句英譯)…])。"""
    lines = text.replace('\r', '').split('\n')
    tags = re.findall(r'\((\w+):([^)]*)\)', lines[0]) if lines else []
    pos = [v for k, v in tags if k == 'pos']
    senses = []
    for block in '\n'.join(lines[1:] if tags else lines).split('\n----\n'):
        yue = eng = exy = exe = ''
        mode = 'exp'
        for ln in block.split('\n'):
            ln = ln.strip()
            if ln == '<explanation>':
                mode = 'exp'
                continue
            if ln == '<eg>':
                mode = 'eg' if not exy else 'skip'   # 每個義項淨係要第一句例句
                continue
            if mode == 'skip' or ':' not in ln:
                continue
            k, v = ln.split(':', 1)
            v = v.strip()
            if mode == 'exp':
                if k == 'yue' and not yue:
                    yue = _unlink(v)
                elif k == 'eng' and not eng and v != 'X':
                    eng = _unlink(v)
            else:
                if k == 'yue' and not exy:
                    exy = _unlink(_JP_TAIL.sub('', v))
                elif k == 'eng' and not exe and v != 'X':
                    exe = _unlink(v)
        if yue or eng:
            senses.append((yue, eng, exy, exe if exy else ''))
    return pos, senses


def load_wordshk(progress=print):
    """讀粵典 CSV，**淨係收「已公開」條目**（授權只包呢啲）。

    回 (單字 {字: [ (粵拼, 詞性, 義項清單) … ]}, 詞語 {詞: (粵拼, 粵語解釋, 英文解釋)})。
    """
    path = _need(WORDSHK_FILE)
    chars = collections.defaultdict(list)
    words = {}
    seen = pub = 0
    with gzip.open(path, 'rt', encoding='utf-8', newline='') as f:
        for r in csv.reader(f):
            if len(r) < 6 or not r[0].isdigit():
                continue          # 頭兩行係匯出時間同版權聲明
            seen += 1
            if r[5] != '已公開':
                continue          # 未公開嘅條目唔屬開放授權
            pub += 1
            heads = []
            for h in r[1].split(','):
                # `銀行:ngan4 hong4:ngan4 hong2` —— 冒號後面每段係一個讀法
                p = h.split(':')
                if p[0]:
                    heads.append((p[0], ' / '.join(x for x in p[1:] if x)))
            pos, senses = _parse_wordshk_content(r[2])
            if not senses:
                continue
            key = int(r[0])
            for w, jp in heads:
                if len(w) == 1:
                    chars[w].append((key, jp, '、'.join(pos), senses))
                elif len(w) <= MAX_WORD_LEN and w not in words:
                    engs = [s[1] for s in senses if s[1]]
                    words[w] = (jp, senses[0][0], '; '.join(dict.fromkeys(engs[:3])))
    for w in chars:
        chars[w].sort(key=lambda e: e[0])   # 條目號細嘅通常係核心義，排前
    if progress:
        progress('粵典：%d 條入面 %d 條已公開 → 單字 %d 個、詞語 %d 個'
                 % (seen, pub, len(chars), len(words)))
    return chars, words


def pack_wordshk_char(entries):
    out = []
    for _, jp, pos, senses in entries[:6]:
        fields = [jp, pos] + [GS.join(s) for s in senses[:6]]
        out.append(US.join(f.replace(US, ' ').replace(RS, ' ') for f in fields))
    return RS.join(out)


# ---------------------------------------------------------------- CC-CEDICT

_CEDICT = re.compile(r'^(\S+) (\S+) \[([^\]]*)\] /(.*)/\s*$')
_XREF = re.compile(r'^(?:(?:old |archaic |ancient |Japanese |erroneous |obscure )*variant of|see |used in |'
                   r'also written |same as |abbr\. for|CL:|Taiwan pr\.|also pr\.)', re.I)


_REF_PAIR = re.compile(r'([^\s\[\]|/;,()]+)\|[^\s\[\]|/;,()]+\[([A-Za-z0-9: ]+)\]')
_REF_ONE = re.compile(r'([^\s\[\]|/;,()]+)\[([A-Za-z0-9: ]+)\]')


def _pretty_refs(d):
    """CC-CEDICT 交叉參考 `著|着[zhao2]`（繁|簡[數字調]）→ `著 (zháo)`，
    `道行[dao4 heng2]` → `道行 (dàohéng)`。簡體同數字調喺繁體 App 度冇意思。"""
    d = _REF_PAIR.sub(lambda m: '%s (%s)' % (m.group(1), pinyin_marks(m.group(2))), d)
    return _REF_ONE.sub(lambda m: '%s (%s)' % (m.group(1), pinyin_marks(m.group(2))), d)


def load_cedict(progress=print):
    """回 (單字 {字: [(拼音, [釋義…], 係咪專名)…]}, 詞語 {繁體: [(拼音, 釋義, 簡體, 係咪專名)…]})。"""
    chars = collections.defaultdict(list)
    words = collections.defaultdict(list)
    for ln in open(_need(CEDICT_FILE), encoding='utf-8'):
        if ln.startswith('#'):
            continue
        m = _CEDICT.match(ln)
        if not m:
            continue
        trad, simp, py, defs = m.groups()
        defs = [_pretty_refs(d.strip()) for d in defs.split('/') if d.strip()]
        proper = py[:1].isupper()     # 專名（人名、地名、姓）拼音大楷開頭
        if len(trad) == 1:
            chars[trad].append((py, defs, proper))
        elif len(trad) <= MAX_WORD_LEN:
            real = [d for d in defs if not _XREF.match(d)]
            if real:
                words[trad].append((py, real, simp, proper))
    if progress:
        progress('CC-CEDICT：單字 %d 個、詞語 %d 個' % (len(chars), len(words)))
    return chars, words


def pack_cedict_char(entries, preferred=''):
    """一個讀音一條；同一個讀音分幾行（例如分開「姓」）就併埋。

    CC-CEDICT 係按拼音字母排（「行」háng 行先），唔係按常用。[preferred] 係碼表嗰欄
    拼音（Unihan 次序，常用音行先，例如 `xíng háng`），照佢排；專名讀音一律擺最後。
    """
    order = preferred.split()

    def key(e):
        k = pinyin_marks(e[0]).lower()
        return (e[2], order.index(k) if k in order else len(order))

    merged = collections.OrderedDict()
    for py, defs, _ in sorted(entries, key=key):
        k = pinyin_marks(py)
        merged.setdefault(k, [])
        for d in defs:
            if d not in merged[k]:
                merged[k].append(d)
    out = []
    for k, defs in list(merged.items())[:6]:
        out.append(k + US + '; '.join(defs[:8]))
    return RS.join(out)


def load_canto():
    """CC-CEDICT 詞語嘅粵拼：{(繁體, 拼音去空格細楷): 粵拼}，另加 {繁體: 粵拼}。"""
    exact, by_word = {}, {}
    for ln in open(_need(CANTO_FILE), encoding='utf-8'):
        if ln.startswith('#'):
            continue
        m = re.match(r'^(\S+) (\S+) \[([^\]]*)\] \{([^}]*)\}', ln)
        if not m:
            continue
        trad, _, py, jp = m.groups()
        exact[(trad, py.replace(' ', '').lower())] = jp
        by_word.setdefault(trad, jp)
    return exact, by_word


# ---------------------------------------------------------------- 詞頻（淨係排序用）

def load_subtlex():
    """SUBTLEX-CH 詞頻（簡體），每百萬詞出現次數。檔案係 GB18030。"""
    out = {}
    total = 33546516.0
    with open(_need(SUBTLEX_FILE), 'rb') as f:
        for i, raw in enumerate(f):
            if i < 3:
                continue
            p = raw.decode('gb18030', 'replace').rstrip('\r\n').split('\t')
            if len(p) >= 2 and p[1].isdigit():
                out[p[0]] = int(p[1]) * 1e6 / total
    return out


def load_hkfreq():
    """粵典語料庫詞頻（公有領域），換算做每百萬。"""
    raw = {}
    for ln in open(_need(WORDSHK_FREQ), encoding='utf-8'):
        p = ln.rstrip('\n').rsplit(',', 1)
        if len(p) == 2 and p[1].isdigit():
            raw[p[0]] = int(p[1])
    total = float(sum(raw.values())) or 1.0
    return {w: n * 1e6 / total for w, n in raw.items()}


# ---------------------------------------------------------------- 詞語揀選

def build_words(known_chars, hk_words, ced_words, canto, sub, hkf, progress=print):
    """揀每個字嘅詞語。

    分數 = log10(1 + SUBTLEX 每百萬) + log10(1 + 粵典語料每百萬) + 粵典有收（+0.5）
           − 專名（冇粵典條目又全部讀音都係專名，−1）。
    兩個詞頻表一個係普通話字幕、一個係香港粵語語料，一齊用先唔會偏向任何一邊。
    """
    exact, jp_by_word = canto
    cand = set(hk_words) | set(ced_words)
    info = {}
    for w in cand:
        ced = ced_words.get(w, [])
        simp = ced[0][2] if ced else w
        proper = bool(ced) and all(e[3] for e in ced) and w not in hk_words
        score = math.log10(1 + sub.get(simp, 0.0)) + math.log10(1 + hkf.get(w, 0.0))
        has_freq = score > 0
        if w in hk_words:
            score += 0.5
        if proper:
            score -= 1.0
        # 詞語個別資料
        non_proper = [e for e in ced if not e[3]] or ced
        py = ' / '.join(dict.fromkeys(pinyin_marks(e[0]) for e in non_proper[:2]))
        defs = []
        for e in non_proper[:2]:
            for d in e[1]:
                if d not in defs:
                    defs.append(d)
        en = '; '.join(defs[:4])
        jp = ''
        if w in hk_words:
            jp = hk_words[w][0]
        if not jp and non_proper:
            jp = exact.get((w, non_proper[0][0].replace(' ', '').lower()), '') or jp_by_word.get(w, '')
        yue, hen = (hk_words[w][1], hk_words[w][2]) if w in hk_words else ('', '')
        src = (SRC_WORDSHK if w in hk_words else 0) | (SRC_CEDICT if ced else 0)
        info[w] = dict(score=score, has_freq=has_freq or w in hk_words, proper=proper,
                       jp=jp, py=py, en=en, yue=yue, hen=hen, src=src)

    by_char = collections.defaultdict(list)
    for w in cand:
        for c in set(w):
            if c in known_chars:
                by_char[c].append(w)
    links = {}
    used = set()
    for c, ws in by_char.items():
        ws.sort(key=lambda w: (-info[w]['score'], len(w), w))
        good = [w for w in ws if info[w]['has_freq'] and not info[w]['proper']]
        pick = good[:WORDS_PER_CHAR]
        if len(pick) < MIN_WORDS:
            rest = [w for w in ws if w not in pick and not info[w]['proper']]
            pick += rest[:MIN_WORDS - len(pick)]
        if pick:
            links[c] = pick
            used.update(pick)
    words = {w: info[w] for w in used}
    if progress:
        progress('詞語：%d 個字有例詞，共 %d 個詞（每字最多 %d 個）'
                 % (len(links), len(words), WORDS_PER_CHAR))
    return words, links


# ---------------------------------------------------------------- 港台字形標準

_MOE_VARIANT = re.compile(r'^「(.)」的異體字。?$')


def load_variant_tables():
    """OpenCC 嘅 HKVariants／TWVariants：{字: 慣用字形}（有幾個取第一個）。"""
    def read(name):
        out = {}
        for ln in open(_need(name), encoding='utf-8'):
            if ln.startswith('#') or '\t' not in ln:
                continue
            k, v = ln.rstrip('\n').split('\t', 1)
            vs = v.split()
            if len(k) == 1 and vs and len(vs[0]) == 1:
                out[k] = vs[0]
        return out
    return read('HKVariants.txt'), read('TWVariants.txt')


#: 呢幾種異體關係係「同一個字唔同寫法／編碼」，攞嚟推標準字形信得過
_SAME_CHAR = ('kZVariant', 'kCompatibilityVariant', 'kTraditionalVariant')


def load_unihan_variants():
    """{字: [可靠異體…]} 同埋《常用字字形表》收咗邊啲字（kHKGlyph）。

    **語義異體（kSemanticVariant）淨係信字形表自己標嗰啲**（來源寫 `<kHKGlyph`）。
    其他來源（Lau、Matthews…）只係話兩個字意思通，唔等於係同一個字 ——
    之前一律信，結果「蟹」推咗做香港寫「蠏」、「吊」變「弔」，兩個都錯。
    """
    var = collections.defaultdict(list)
    hkglyph = set()
    for fn in ('Unihan_Variants.txt', 'Unihan_DictionaryLikeData.txt'):
        for ln in open(_need('unihan/' + fn), encoding='utf-8'):
            if ln.startswith('#') or '\t' not in ln:
                continue
            u, f, v = ln.rstrip('\n').split('\t', 2)
            c = chr(int(u[2:], 16))
            if f == 'kHKGlyph':
                hkglyph.add(c)
            elif f in _SAME_CHAR or f == 'kSemanticVariant':
                for tok in v.split():
                    if f == 'kSemanticVariant' and 'kHKGlyph' not in tok:
                        continue
                    cp = int(tok.split('<')[0][2:], 16)
                    if cp != ord(c):
                        var[c].append(chr(cp))
    return var, hkglyph


def moe_standard(zh_packed):
    """教育部釋義如果淨係一句「「X」的異體字。」就回 X；有正式釋義回 ''；冇條目回 None。"""
    if not zh_packed:
        return None
    targets = set()
    for entry in zh_packed.split(RS):
        text = entry.split(US, 1)[-1].strip()
        m = _MOE_VARIANT.match(text)
        if not m:
            return ''
        targets.add(m.group(1))
    return sorted(targets)[0] if len(targets) == 1 else ''


def standards(chars, moe):
    """每個字嘅香港／台灣標準字形。

    香港：OpenCC HKVariants 有寫就跟佢（衛→衞、溫→温、說→説）；
          唔係就睇《常用字字形表》（Unihan kHKGlyph）有冇收呢個字，冇就搵佢收咗嘅異體。
          字形表同一個編號收兩個寫法（綫／線、裏／裡）嗰啲，兩個都當香港標準。
    台灣：教育部《重編國語辭典修訂本》有正式釋義就係正字；釋義淨係「「X」的異體字」就跟 X；
          教育部冇收就睇 OpenCC TWVariants（着→著），再唔係就搵有正式條目嘅異體。

    @param moe {字: moe_standard() 嘅結果}
    """
    hkv, twv = load_variant_tables()
    var, hkglyph = load_unihan_variants()
    hk_values = set(hkv.values())
    hk, tw = {}, {}
    for c in chars:
        # 香港
        if c in hkv:
            hk[c] = hkv[c]
        elif c in hkglyph or c in hk_values:
            hk[c] = c
        else:
            alt = next((v for v in var.get(c, []) if v in hkglyph), None)
            if alt:
                hk[c] = hkv.get(alt, alt)
        # 台灣
        st = moe.get(c)
        if st == '':
            tw[c] = c
        elif st:
            tw[c] = st
        elif c in twv:
            tw[c] = twv[c]
        else:
            alt = next((v for v in var.get(c, []) if moe.get(v) == ''), None)
            if alt:
                tw[c] = alt
    return hk, tw
