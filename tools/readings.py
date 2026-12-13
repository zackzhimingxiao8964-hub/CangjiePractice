# -*- coding: utf-8 -*-
"""補齊漢字讀音：粵拼、普通話拼音、注音。

Unihan 得 kMandarin 44348 個字、kCantonese 29936 個字，碼表入面十萬個字有
一大半（多數係擴展 B 區以上嘅罕用字）根本冇讀音資料。字典查出嚟成版空白，
所以呢度用三層補：

  1. **字典**    kMandarin／kCantonese，冇就順住 kHanyuPinyin、kXHC1983、
                 kTGHZ2013、kHanyuPinlu、kSMSZD2003Readings、kCheungBauer 搵。
  2. **異體字**  相容漢字、繁簡、異體（kCompatibilityVariant 等）借讀音。
  3. **聲旁**    形聲字：由 IDS 拆出形旁（同個字嘅部首對得上嗰件）同聲旁，
                 再由「同一個聲旁、已知讀音」嗰班字投票決定讀邊個音。

第 1 層係字典講嘅，第 2、3 層係推出嚟嘅，`SRC_*` 會標住，UI 要話畀人知。
第 3 層準確率見 `evaluate()`（攞有讀音嘅字做交叉驗證）。
"""
import collections
import os
import re
import unicodedata

from build_split import load_ids, parse, is_comp
from bopomofo import line_to_bopomofo, to_bopomofo

D = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'data') + os.sep

# 讀音來源。存落資料庫 chars.rsrc，粵拼佔低 4 bit，普拼高 4 bit。
SRC_NONE, SRC_DICT, SRC_VARIANT, SRC_PHONETIC, SRC_GUESS = 0, 1, 2, 3, 4

# 聲旁投票一致度去到幾多先當「推導」，唔夠就當「存疑」（SRC_GUESS）。
CONF_HIGH = 0.7

READING_FIELDS = (
    'kMandarin', 'kCantonese', 'kHanyuPinyin', 'kXHC1983', 'kTGHZ2013',
    'kHanyuPinlu', 'kSMSZD2003Readings', 'kCheungBauer', 'kRSUnicode',
    'kCompatibilityVariant', 'kTraditionalVariant', 'kSimplifiedVariant',
    'kSemanticVariant', 'kSpecializedSemanticVariant', 'kZVariant',
)

VARIANT_FIELDS = ('kCompatibilityVariant', 'kTraditionalVariant', 'kSimplifiedVariant',
                  'kSemanticVariant', 'kSpecializedSemanticVariant', 'kZVariant')

# Unihan 未有異體欄嘅新字，人手指返本字（借本字讀音，來源照標「異體」）。
# U+2B81E（Unicode 18.0）係 U+6B25「欥」拆出嚟嘅日字旁寫法，見 build_db.py 個 SUPPLEMENT。
# 唔補嘅話，聲旁推導會將佢當「日」形「欠」聲，讀成 qiàn／him3。
EXTRA_VARIANTS = {
    0x2B81E: (0x6B25,),
}

# 214 部首喺字入面嘅寫法。IDS 用返正常漢字寫部件，所以除咗部首本字，
# 仲要收埋佢喺字入面嗰個變形（水→氵氺、心→忄、艸→艹…），唔係認唔出形旁。
RAD_FORMS = {
    5: 'ø乚', 9: '亻', 12: 'ﾂ丷', 18: '刂', 26: '㔾', 27: '厈', 42: '⺌⺍',
    43: '尣兀', 47: '川巜', 58: '彑⺕', 61: '忄⺗', 62: 'ㄈ', 63: '戸户',
    64: '扌龵', 66: '攵', 71: '旡', 78: '歺', 80: '母毌', 85: '氵氺',
    86: '灬', 87: '爫爪', 90: '丬', 93: '牜', 94: '犭', 96: '王玊',
    102: '甲', 103: '⺪疋', 113: '礻', 118: '⺮', 120: '糹纟', 122: '罒罓',
    123: '⺶⺷羊', 125: '耂', 129: '⺻', 130: '⺼', 140: '艹艸', 145: '衤',
    146: '西覀', 149: '訁讠', 154: '贝', 157: '𧾷', 159: '车', 162: '辶⻍⻎辵',
    163: '阝', 167: '釒钅', 168: '镸长', 169: '门', 170: '阝𨸏', 173: '⻗',
    177: '⾰', 178: '韦', 181: '页', 182: '风', 183: '飞', 184: '飠饣',
    187: '马', 195: '鱼', 196: '鸟', 197: '卤', 199: '麦', 201: '黄',
    205: '黾', 210: '齐', 211: '齿', 212: '龙', 213: '龟',
}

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


def rad_forms(n):
    """第 n 部喺字入面認得嘅所有寫法。"""
    if not 1 <= n <= 214:
        return frozenset()
    out = {RADICALS[n - 1], chr(0x2F00 + n - 1)}     # 康熙部首區都算
    out.update(RAD_FORMS.get(n, ''))
    out.discard('ø')
    return frozenset(out)


def load_unihan(fields=READING_FIELDS, unihan_dir=D + 'unihan/'):
    uni = collections.defaultdict(dict)
    want = set(fields)
    for fn in ('Unihan_Readings.txt', 'Unihan_DictionaryLikeData.txt',
               'Unihan_IRGSources.txt', 'Unihan_OtherMappings.txt', 'Unihan_Variants.txt'):
        for ln in open(unihan_dir + fn, encoding='utf-8'):
            if ln.startswith('#') or '\t' not in ln:
                continue
            u, f, v = ln.rstrip('\n').split('\t', 2)
            if f in want:
                uni[int(u[2:], 16)][f] = v
    return uni


# ---------- 由 Unihan 各欄抽讀音 ----------

_PY_TOKEN = re.compile(r'[a-zA-ZüÜÀ-ǜ]+[1-5]?')


def _clean_py(tok):
    """順手隔走源資料嘅爛音（'zǹ'、'l̀' 之類）—— 轉得到注音先當佢係拼音。"""
    tok = tok.strip(' ,')
    return tok if tok and not tok.isupper() and to_bopomofo(tok) else ''


def dict_mandarin(u):
    """普通話讀音，最多兩個，字典排先。"""
    out = []

    def add(x):
        x = _clean_py(x)
        if x and x.lower() not in [o.lower() for o in out]:
            out.append(x)

    for x in u.get('kMandarin', '').split():
        add(x)
    for f in ('kXHC1983', 'kTGHZ2013', 'kHanyuPinyin'):
        for seg in u.get(f, '').split():
            if ':' in seg:
                for x in seg.split(':', 1)[1].split(','):
                    add(x)
    for x in re.findall(r'([a-züÀ-ǜ]+)\(\d+\)', u.get('kHanyuPinlu', '')):
        add(x)
    for seg in u.get('kSMSZD2003Readings', '').split():
        for x in seg.split('粵')[0].split(','):    # 「sān,sàn粵saam1」咁樣寫嘅
            add(x)
    return out[:2]


def mandarin_tw(u, py):
    """注音要用嘅普通話讀音次序 —— 台灣音行先。

    UAX #38 講明 kMandarin：「The most customary pīnyīn reading for this ideograph.
    When there are two values, then the first is preferred for zh-Hans (CN) and the
    second is preferred for zh-Hant (TW). When there is only one value, it is
    appropriate for both.」注音係台灣用嘅，所以有兩個值嗰陣要調轉；得一個值兩邊通用，
    照原樣。字典冇收、靠異體字或者聲旁推返嚟嗰啲根本冇兩地之分，一樣照原樣。

        >>> mandarin_tw({'kMandarin': 'de dì'}, ['de', 'dì'])      # 地
        ['dì', 'de']
    """
    km = [x for x in (_clean_py(t) for t in u.get('kMandarin', '').split()) if x]
    if len(km) < 2:
        return list(py)
    tw = [km[1], km[0]]
    low = {t.lower() for t in tw}
    return tw + [x for x in py if x.lower() not in low]


def dict_cantonese(u):
    """粵拼，最多三個。"""
    out = []

    def add(x):
        x = x.strip(' ,')
        if re.fullmatch(r'[a-z]+[1-6]', x) and x not in out:
            out.append(x)

    for x in u.get('kCantonese', '').split():
        add(x)
    for seg in u.get('kSMSZD2003Readings', '').split():
        if '粵' in seg:
            for x in seg.split('粵', 1)[1].split(','):
                add(x)
    cb = u.get('kCheungBauer', '')
    if cb.count(';') >= 2:
        for x in cb.split(';')[2].split(','):
            add(x)
    return out[:3]


def compat_of(cp):
    """康熙部首「⼀」、部首補充「⺅」、相容漢字之類，NFKC 拆返做正常漢字。

    Unihan 唔收康熙部首區，呢啲字查極都冇音，但佢哋根本就係漢字嘅另一個碼位。
    """
    s = unicodedata.normalize('NFKC', chr(cp))
    return ord(s) if len(s) == 1 and s != chr(cp) else None


def variants_of(u, cp=None):
    """異體字碼位。順序 = 借讀音嘅優先次序。"""
    out = []
    if cp is not None:
        c = compat_of(cp)
        if c:
            out.append(c)
        out.extend(EXTRA_VARIANTS.get(cp, ()))
    for f in VARIANT_FIELDS:
        for tok in u.get(f, '').split():
            m = re.match(r'U\+([0-9A-Fa-f]+)', tok)
            if m:
                cp = int(m.group(1), 16)
                if cp not in out:
                    out.append(cp)
    return out


# ---------- 聲旁 ----------

def _top_parts(node):
    """IDS 頂層部件。⿰⿱ 之類拆兩件，⿲⿳ 拆三件；再拆落去意義唔大。"""
    if node is None or isinstance(node, str):
        return []
    return [k if isinstance(k, str) else None for k in node[1]]


# 部首認唔出嗰陣，聲旁擺喺邊件。漢字絕大部分係左形右聲、上形下聲，
# 包圍結構就係被包住嗰件做聲旁。索引由 0 起。
FALLBACK_POS = {'⿰': 1, '⿱': 1, '⿲': 2, '⿳': 2, '⿴': 1, '⿵': 1,
                '⿶': 1, '⿷': 1, '⿸': 1, '⿹': 1, '⿺': 1}


def phonetic_of(ch, ids, rad):
    """揀形聲字嘅聲旁。

    首選係「拆走同部首對得上嗰件，淨低一件」；部首認唔出（部件寫法對唔上、
    或者根本冇 kRSUnicode）就退而求其次，照左形右聲嘅慣例揀。估錯咗嘅
    喺投票嗰步一致度自然低，會標做存疑。
    """
    s = ids.get(ch)
    # BMP compatibility forms may teach a distinct shape, but adding them to
    # the phonetic graph changes even unrelated, already shipped readings.
    # Keep the v10 reading model until those inferences have independent evidence.
    if not s or any(0xF900 <= ord(c) <= 0xFAFF for c in s):
        return None
    node, _ = parse(s)
    if node is None or isinstance(node, str):
        return None
    kids = _top_parts(node)
    if any(k is None for k in kids) or ch in kids:
        return None
    forms = rad_forms(rad)
    rest = [k for k in kids if k not in forms] if forms else kids
    if forms and len(rest) == 1 and len(rest) < len(kids):
        return rest[0]
    pos = FALLBACK_POS.get(node[0])
    return kids[pos] if pos is not None and pos < len(kids) else None


def build_phonetic_map(chars, ids, rads):
    """{字: 聲旁}。只收拆得出、聲旁本身係漢字嗰啲。"""
    out = {}
    for ch in chars:
        p = phonetic_of(ch, ids, rads.get(ch, 0))
        if p and is_comp(p) and p != ch:
            out[ch] = p
    return out


def vote(entries, cond=''):
    """一班同聲旁字投票，返 (讀音, 一致度)。

    `entries` 係 [(對音, 讀音)] —— 「對音」即係另一種讀音（推粵拼嗰陣就係拼音，
    反之亦然）。同一個聲旁之下，讀音分歧多數同時反映喺兩種讀音度，所以隻字自己
    有對音嘅話，先篩返對音夾得埋嗰批，準確率高一大截（見 `evaluate`）。

    投票分兩層：先夾聲韻，再喺贏咗嗰批入面夾聲調。一致度 = 聲韻嗰層嘅得票比例。
    """
    if not entries:
        return '', 0.0
    pick = entries
    if cond:
        base = _toneless(cond)
        same = [e for e in entries if e[0] and _toneless(e[0]) == base]
        if same:
            pick = same
    g = [r for _, r in pick]
    c = collections.Counter(_toneless(r) for r in g)
    top = max(c.values())
    stem = sorted([k for k, n in c.items() if n == top])[0]
    sub = collections.Counter(r for r in g if _toneless(r) == stem)
    best = max(sub.values())
    return sorted([k for k, n in sub.items() if n == best])[0], top / len(g)


def infer_by_phonetic(known, phon, cond=None, exclude=None, rounds=3):
    """{字: (推導讀音, 一致度)}：同一個聲旁、有已知讀音嗰班字投票。

    `known` 係 {字: 讀音}（只取首選），`cond` 係另一種讀音嘅 {字: 讀音}，
    `exclude` 係交叉驗證嗰陣要當佢冇讀音嘅字。

    投票係一層層擴散嘅 —— 頭一輪淨係由已知音投，之後幾輪連推導音都計埋，
    咁「⿰亻喬」呢類聲旁本身都係罕用字嘅先至補得到；越後嘅輪次建基於越多推導
    音，所以一致度會逐輪打折。
    """
    exclude = exclude or set()
    cond = cond or {}
    entries = collections.defaultdict(list)
    for ch, p in phon.items():
        if ch in known and ch not in exclude:
            entries[p].append((cond.get(ch, ''), known[ch]))
    out = {}
    for rnd in range(rounds):
        added = {}
        for ch, p in phon.items():
            if ch in out or (ch in known and ch not in exclude):
                continue
            ent = entries.get(p)
            if not ent and p in known and p not in exclude:
                ent = [(cond.get(p, ''), known[p])]      # 聲旁自己個音都算一票
            r, conf = vote(ent or [], cond.get(ch, ''))
            if r:
                added[ch] = (r, conf * (0.85 ** rnd))
        if not added:
            break
        out.update(added)
        for ch, (r, _) in added.items():
            p = phon.get(ch)
            if p and len(entries[p]) < 40:
                entries[p].append((cond.get(ch, ''), r))
    return out


# ---------- 交叉驗證 ----------

def evaluate(known, phon, cond=None, sample=6000, seed=20260909, indent='  '):
    """抽一批有字典音嘅字，當佢冇音，睇推導對唔對。"""
    import random
    rnd = random.Random(seed)
    pool = [ch for ch in phon if ch in known]
    rnd.shuffle(pool)
    hold = set(pool[:sample])
    guess = infer_by_phonetic(known, phon, cond=cond, exclude=hold)
    stat = collections.defaultdict(lambda: [0, 0, 0])
    for ch in hold:
        g = guess.get(ch)
        if not g:
            stat['miss'][0] += 1
            continue
        r, conf = g
        real = known[ch]
        b = stat['高信心' if conf >= CONF_HIGH else '存疑']
        b[0] += 1
        b[1] += r == real
        b[2] += _toneless(r) == _toneless(real)
    n = len(hold)
    print('%s交叉驗證 %d 字，估唔到 %d' % (indent, n, stat['miss'][0]))
    for k in ('高信心', '存疑'):
        b = stat[k]
        if b[0]:
            print('%s  %s %5d 字：全對 %2.0f%%、聲韻啱 %2.0f%%'
                  % (indent, k, b[0], 100 * b[1] / b[0], 100 * b[2] / b[0]))
    return stat


def _toneless(r):
    import unicodedata
    d = unicodedata.normalize('NFD', r.rstrip('123456'))
    return ''.join(c for c in d if not unicodedata.combining(c))


# ---------- 一次過補齊 ----------

def complete(cps, uni=None, ids=None, verbose=True, keep_guess=False):
    """{cp: (粵拼, 粵拼來源, 拼音, 拼音來源, 注音)}。cps 係要補嘅字碼位。

    `keep_guess` 預設 False：聲旁投票一致度唔夠 `CONF_HIGH` 嗰批（交叉驗證得
    兩成幾啱）寧願唔要 —— 讀錯過冇得讀更誤導。開返佢就會連存疑嗰批都收，
    來源標 `SRC_GUESS`，UI 記住要分開標示。

    每個字返 `(粵拼, 粵拼來源, 拼音, 拼音來源, 注音, 兩地音有冇分歧)`。注音跟台灣
    審定音（見 [mandarin_tw]），所以有分歧嗰陣同拼音欄次序唔同。
    """
    uni = uni if uni is not None else load_unihan()
    ids = ids if ids is not None else load_ids([D + 'ids.txt', D + 'ids-ext-cdef.txt'])
    cps = list(cps)

    jp = {}     # cp -> [讀音]
    py = {}
    py_tw = {}  # cp -> [讀音]，台灣音行先，淨係畀注音用（見 mandarin_tw）
    for cp in cps:
        u = uni.get(cp, {})
        c = dict_cantonese(u)
        m = dict_mandarin(u)
        if c:
            jp[cp] = c
        if m:
            py[cp] = m
            py_tw[cp] = mandarin_tw(u, m)
    if verbose:
        print('字典音：粵拼 %d、拼音 %d（共 %d 字）' % (len(jp), len(py), len(cps)))

    # --- 異體字 ---
    src_jp = {cp: SRC_DICT for cp in jp}
    src_py = {cp: SRC_DICT for cp in py}
    for _ in range(3):                       # 異體鏈可能要行幾步
        added = 0
        for cp in cps:
            vs = variants_of(uni.get(cp, {}), cp)
            if cp not in jp:
                for v in vs:
                    if v in jp and src_jp.get(v) == SRC_DICT:
                        jp[cp], src_jp[cp] = jp[v], SRC_VARIANT
                        added += 1
                        break
            if cp not in py:
                for v in vs:
                    if v in py and src_py.get(v) == SRC_DICT:
                        py[cp], src_py[cp] = py[v], SRC_VARIANT
                        py_tw[cp] = py_tw.get(v, py[v])   # 連本字嗰個台灣序一齊借
                        added += 1
                        break
        if not added:
            break
    if verbose:
        print('加異體字：粵拼 %d、拼音 %d' % (len(jp), len(py)))

    # --- 聲旁 ---
    rads = {}
    for cp in cps:
        v = uni.get(cp, {}).get('kRSUnicode', '')
        m = re.match(r"(\d+)'*\.", v.split()[0]) if v else None
        rads[chr(cp)] = int(m.group(1)) if m else 0
    phon = build_phonetic_map([chr(cp) for cp in cps], ids, rads)
    if verbose:
        print('拆到聲旁 %d 字' % len(phon))

    # 拼音行先，跟住粵拼可以攞（連推導嘅）拼音做對音篩。
    for name, table, src, other in (('拼音', py, src_py, jp), ('粵拼', jp, src_jp, py)):
        known = {chr(cp): v[0] for cp, v in table.items()}
        cond = {chr(cp): v[0] for cp, v in other.items()}
        if verbose:
            print(' %s 推導：' % name)
            evaluate(known, phon, cond={k: v for k, v in cond.items()})
        for ch, (r, conf) in infer_by_phonetic(known, phon, cond=cond).items():
            cp = ord(ch)
            if cp in table or (conf < CONF_HIGH and not keep_guess):
                continue
            table[cp] = [r]
            src[cp] = SRC_PHONETIC if conf >= CONF_HIGH else SRC_GUESS
        if verbose:
            print('  補完 %s：%d 字（字典 %d、異體 %d、聲旁 %d、存疑 %d）'
                  % (name, len(table),
                     *[sum(1 for v in src.values() if v == s)
                       for s in (SRC_DICT, SRC_VARIANT, SRC_PHONETIC, SRC_GUESS)]))

    out = {}
    unconverted = []
    for cp in cps:
        j = ' '.join(jp.get(cp, []))
        pl = py.get(cp, [])
        p = ' '.join(pl)
        # 注音跟台灣音，拼音欄照 Unihan 原本次序（大陸音行先）
        tw = py_tw.get(cp) or pl
        b = line_to_bopomofo(' '.join(tw))
        if p and not b:
            unconverted.append((chr(cp), p))
        # 兩地讀音有分歧（注音第一個音唔係拼音第一個）—— UI 要標返出嚟，
        # 唔係讀者會以為個注音／拼音其中一個標錯咗。
        out[cp] = (j, src_jp.get(cp, SRC_NONE), p, src_py.get(cp, SRC_NONE), b,
                   1 if tw != pl else 0)
    if verbose:
        print('注音：%d 字；%d 個拼音轉唔到%s'
              % (sum(1 for v in out.values() if v[4]), len(unconverted),
                 '（' + '、'.join('%s %s' % x for x in unconverted[:8]) + '）'
                 if unconverted else ''))
    return out


if __name__ == '__main__':
    import sqlite3
    import sys
    path = sys.argv[1] if len(sys.argv) > 1 else D + 'cangjie.db'
    db = sqlite3.connect(path)
    cps = [r[0] for r in db.execute('SELECT cp FROM chars WHERE tier BETWEEN 1 AND 9')]
    res = complete(cps)
    n_bpmf = sum(1 for v in res.values() if v[4])
    print('注音 %d 字（其中 %d 字兩地讀音有分歧，注音跟台灣審定音）'
          % (n_bpmf, sum(1 for v in res.values() if v[5])))
    for cp in (0x4E00, 0x3400, 0x20000, 0x2A6B2, 0x30000):
        print('U+%04X %s %s' % (cp, chr(cp), res.get(cp)))
