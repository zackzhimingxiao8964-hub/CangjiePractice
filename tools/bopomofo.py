# -*- coding: utf-8 -*-
"""漢語拼音 → 注音符號（ㄅㄆㄇㄈ）。

Unihan 冇注音欄位，台灣注音係由普通話拼音機械轉換返嚟嘅。轉換本身係一對一
嘅（拼音同注音都係同一套音位嘅兩種寫法），所以結果準確；但**台灣教育部審定
音同大陸普通話讀音本身有分歧**（「和」hàn／hé、「危」ㄨㄟˊ／wēi 之類），
呢啲差異唔係轉換錯，係兩地標準本來就唔同。

    >>> to_bopomofo('lüè')
    'ㄌㄩㄝˋ'
    >>> to_bopomofo('zhuāng')
    'ㄓㄨㄤ'
    >>> to_bopomofo('le')          # 冇調符 = 輕聲，點標喺前面
    '˙ㄌㄜ'

`self_test()` 會拉晒 Unihan kMandarin 出現過嘅音節行一次，確保冇漏。
"""
import re
import unicodedata

INITIALS = [
    ('zh', 'ㄓ'), ('ch', 'ㄔ'), ('sh', 'ㄕ'),
    ('b', 'ㄅ'), ('p', 'ㄆ'), ('m', 'ㄇ'), ('f', 'ㄈ'),
    ('d', 'ㄉ'), ('t', 'ㄊ'), ('n', 'ㄋ'), ('l', 'ㄌ'),
    ('g', 'ㄍ'), ('k', 'ㄎ'), ('h', 'ㄏ'),
    ('j', 'ㄐ'), ('q', 'ㄑ'), ('x', 'ㄒ'),
    ('r', 'ㄖ'), ('z', 'ㄗ'), ('c', 'ㄘ'), ('s', 'ㄙ'),
]

# 韻母。長嘅排先，切之前會由頭試到尾。
FINALS = [
    ('iang', 'ㄧㄤ'), ('iong', 'ㄩㄥ'), ('uang', 'ㄨㄤ'), ('üan', 'ㄩㄢ'),
    ('ian', 'ㄧㄢ'), ('iao', 'ㄧㄠ'), ('ing', 'ㄧㄥ'), ('ong', 'ㄨㄥ'),
    ('uai', 'ㄨㄞ'), ('uan', 'ㄨㄢ'), ('ang', 'ㄤ'), ('eng', 'ㄥ'),
    ('üe', 'ㄩㄝ'), ('ün', 'ㄩㄣ'), ('ia', 'ㄧㄚ'), ('ie', 'ㄧㄝ'),
    ('in', 'ㄧㄣ'), ('iu', 'ㄧㄡ'), ('ua', 'ㄨㄚ'), ('uo', 'ㄨㄛ'),
    ('ui', 'ㄨㄟ'), ('un', 'ㄨㄣ'), ('ai', 'ㄞ'), ('ei', 'ㄟ'),
    ('ao', 'ㄠ'), ('ou', 'ㄡ'), ('an', 'ㄢ'), ('en', 'ㄣ'),
    ('er', 'ㄦ'), ('ê', 'ㄝ'), ('a', 'ㄚ'), ('o', 'ㄛ'),
    ('e', 'ㄜ'), ('i', 'ㄧ'), ('u', 'ㄨ'), ('ü', 'ㄩ'),
]

# 整個音節都唔跟切分規則嘅。
WHOLE = {
    # 空韻：ㄓㄔㄕㄖㄗㄘㄙ 單獨成音節，注音唔寫韻母
    'zhi': 'ㄓ', 'chi': 'ㄔ', 'shi': 'ㄕ', 'ri': 'ㄖ',
    'zi': 'ㄗ', 'ci': 'ㄘ', 'si': 'ㄙ',
    # 零聲母（y／w 開頭）
    'yi': 'ㄧ', 'ya': 'ㄧㄚ', 'ye': 'ㄧㄝ', 'yai': 'ㄧㄞ', 'yao': 'ㄧㄠ',
    'you': 'ㄧㄡ', 'yan': 'ㄧㄢ', 'yin': 'ㄧㄣ', 'yang': 'ㄧㄤ', 'ying': 'ㄧㄥ',
    'yo': 'ㄧㄛ', 'yong': 'ㄩㄥ', 'yu': 'ㄩ', 'yue': 'ㄩㄝ', 'yuan': 'ㄩㄢ',
    'yun': 'ㄩㄣ',
    'wu': 'ㄨ', 'wa': 'ㄨㄚ', 'wo': 'ㄨㄛ', 'wai': 'ㄨㄞ', 'wei': 'ㄨㄟ',
    'wan': 'ㄨㄢ', 'wen': 'ㄨㄣ', 'wang': 'ㄨㄤ', 'weng': 'ㄨㄥ', 'wong': 'ㄨㄥ',
    # 鼻音成音節同嘆詞。ㄫ（兀）係注音符號表入面嘅字母，不過現行國語冇呢個音，
    # 台灣審定音亦冇（「嗯」台灣讀 ㄣ）—— 得大陸嘅 ng／ǹg 呢類嘆詞先用得着。
    'm': 'ㄇ', 'n': 'ㄋ', 'ng': 'ㄫ', 'hm': 'ㄏㄇ', 'hng': 'ㄏㄫ',
    'ê': 'ㄝ', 'er': 'ㄦ',
    # 擬聲／方言音節，正規表冇收
    'biang': 'ㄅㄧㄤ', 'fiao': 'ㄈㄧㄠ', 'din': 'ㄉㄧㄣ', 'bong': 'ㄅㄨㄥ',
    'nia': 'ㄋㄧㄚ', 'rua': 'ㄖㄨㄚ', 'chua': 'ㄔㄨㄚ', 'dia': 'ㄉㄧㄚ',
    'lia': 'ㄌㄧㄚ', 'nun': 'ㄋㄨㄣ', 'den': 'ㄉㄣ', 'eng': 'ㄥ',
}

# 聲調符號。一聲唔標調號；輕聲用「˙」，而且照教育部《國語注音符號手冊》
# 同《重編國語辭典修訂本》嘅寫法標喺注音符號**前面**（「了」＝ ˙ㄌㄜ、
# 「蘿蔔」＝ ㄌㄨㄛˊ ˙ㄅㄛ），唔係後面。index = 聲調 1–4。
TONES = ('', 'ˊ', 'ˇ', 'ˋ')
NEUTRAL = '˙'

_COMBINING = {'̄': 1, '́': 2, '̌': 3, '̀': 4}


def split_tone(s):
    """'lüè' -> ('lüe', 4)。接受組合符號、ü／v／u:，同埋 'lue4' 式數字調。

    冇調符就係 0 —— 拼音正字法冇調符即係輕聲（Unihan 亦係咁寫：「了」kMandarin
    寫 le、「的」寫 de），所以 0 當輕聲處理，唔係「唔知調」。
    """
    s = s.strip().lower().replace('u:', 'ü').replace('v', 'ü')
    m = re.fullmatch(r'([a-zü]+)([1-5])', s)
    if m:
        return m.group(1), int(m.group(2)) % 5
    tone = 0
    out = []
    for c in unicodedata.normalize('NFD', s):
        if c in _COMBINING:
            tone = _COMBINING[c]
        else:
            out.append(c)
    return unicodedata.normalize('NFC', ''.join(out)), tone


def to_bopomofo(pinyin):
    """單個音節：'zhuāng' -> 'ㄓㄨㄤ'。轉唔到就交白卷（返 ''）。"""
    syl, tone = split_tone(pinyin)
    if not syl:
        return ''
    body = _plain(syl)
    if body is not None:
        return _mark(body, tone)
    # 「浬 hǎilǐ」「瓩 qiānwǎ」呢類，一個字寫成一個多音節詞：逐個音節各自帶調
    parts = _split_syllables(syl)
    if not parts or len(parts) < 2:
        return ''
    tones = _tone_positions(pinyin)
    out, at = [], 0
    for p in parts:
        t = next((tn for i, tn in tones if at <= i < at + len(p)), 0)
        out.append(_mark(_plain(p), t))
        at += len(p)
    return ''.join(out)


def _mark(body, tone):
    """標調。輕聲（tone 0）個點喺前面，其餘調號跟喺後面。"""
    return NEUTRAL + body if tone == 0 else body + TONES[tone - 1]


def _tone_positions(pinyin):
    """[(剝調後嘅字元位置, 聲調)]，畀多音節嗰條路搵返每段自己個調。"""
    out, i = [], 0
    for c in unicodedata.normalize('NFD', pinyin.strip().lower()):
        if c in _COMBINING:
            out.append((max(i - 1, 0), _COMBINING[c]))
        elif not unicodedata.combining(c):
            i += 1
    return out


def _split_syllables(s):
    """'yingcun' -> ['ying', 'cun']。貪心由長到短切，切唔清就返 None。"""
    if not s:
        return []
    for n in range(min(6, len(s)), 0, -1):
        head = s[:n]
        if head in WHOLE or _plain(head):
            rest = _split_syllables(s[n:])
            if rest is not None:
                return [head] + rest
    return None


def _plain(syl):
    """唔理聲調嘅單音節轉換，畀 _split_syllables 試切用。"""
    if syl in WHOLE:
        return WHOLE[syl]
    for ini, bo_i in INITIALS:
        if syl.startswith(ini):
            rest = syl[len(ini):]
            if ini in ('j', 'q', 'x') and rest.startswith('u'):
                rest = 'ü' + rest[1:]
            bo_f = dict(FINALS).get(rest)
            return bo_i + bo_f if bo_f else None
    return dict(FINALS).get(syl)


def line_to_bopomofo(reading):
    """一行讀音（'yī' 或者 'hǎo hào'）逐個轉；轉唔到嗰個唔要，剩低照出。"""
    return ' '.join(filter(None, (to_bopomofo(p) for p in reading.split())))


def self_test(unihan_dir=None):
    """行勻 Unihan kMandarin 出現過嘅音節，報告轉唔到嘅。"""
    import collections
    import os
    unihan_dir = unihan_dir or os.path.join(
        os.path.dirname(os.path.abspath(__file__)), 'data', 'unihan')
    syls = collections.Counter()
    for fn in ('Unihan_Readings.txt',):
        for ln in open(os.path.join(unihan_dir, fn), encoding='utf-8'):
            if ln.startswith('#') or '\t' not in ln:
                continue
            _, f, v = ln.rstrip('\n').split('\t', 2)
            if f in ('kMandarin', 'kHanyuPinyin', 'kXHC1983', 'kTGHZ2013',
                     'kHanyuPinlu', 'kSMSZD2003Readings'):
                for tok in re.findall(r'[a-zA-ZüÜÀ-ǿ]+', v.split('粵')[0]):
                    if tok.isascii() and tok.isupper():
                        continue
                    syls[split_tone(tok)[0]] += 1
    bad = {s: n for s, n in syls.items() if s and not to_bopomofo(s)}
    print('音節 %d 個，轉唔到 %d 個' % (len(syls), len(bad)))
    for s, n in sorted(bad.items(), key=lambda x: -x[1])[:40]:
        print('  %-10s %d' % (s, n))
    return bad


if __name__ == '__main__':
    for t in ('yī', 'hǎo', 'lüè', 'zhuāng', 'ér', 'ng', 'shī', 'jú', 'qù', 'xuě',
              'le', 'de', 'bo', 'weng'):
        print(t, '->', to_bopomofo(t))
    self_test()
