# -*- coding: utf-8 -*-
"""逐字拆碼：將每個字嘅倉頡碼對準佢嘅部件。

用 CHISE／CJKVI 嘅 IDS 資料攞部件，再試將個字嘅倉頡碼切成幾段，
每段會標明全碼、首尾、首次尾等規則，或標成推定字形碼（L）。
整組取碼要同碼表一致。部件配對由算法推算，唔等於經人手逐字校訂。

部件本身嘅碼唔一定等於佢喺字入面貢獻嘅碼（例如「亻」單獨係 HL，
喺字入面只出 O），呢啲對應係用反覆推斷（見 _learn）自動學返嚟。
"""
import re, collections

from blocks import is_han
from cangjie_aliases import ALIASES

SPLIT_PROFILE = 'cjkvi-ids-v11'

OPS = {0x2FF0: 2, 0x2FF1: 2, 0x2FF2: 3, 0x2FF3: 3, 0x2FF4: 2, 0x2FF5: 2,
       0x2FF6: 2, 0x2FF7: 2, 0x2FF8: 2, 0x2FF9: 2, 0x2FFA: 2, 0x2FFB: 2}

# 可以做部件嘅字：漢字、康熙／CJK 部首、基本筆畫。其餘（圈碼 ②、&CDP-xxxx; 等）唔要。
def is_comp(ch):
    if len(ch) != 1:  # An unresolved &CDP-...; entity is not a Unicode component.
        return False
    o = ord(ch)
    return (is_han(o)
            or 0x2E80 <= o <= 0x2EF3 or 0x2F00 <= o <= 0x2FD5 or 0x31C0 <= o <= 0x31E3)


# CJKVI IDS 未收嘅新字。上游有就用上游。
IDS_EXTRA = {
    '\U0002B81E': '⿰日欠',     # Unicode 18.0：「欥」嘅日字旁寫法
}


def load_ids(paths):
    """{字: IDS 字串}，同一個字有多個寫法時取傳統字形嗰個。"""
    out = {}
    for p in paths:
        for ln in open(p, encoding='utf-8'):
            if ln.startswith('#'):
                continue
            f = ln.rstrip('\n').split('\t')
            if len(f) < 3 or not f[0].startswith('U+') or len(f[1]) != 1:
                continue
            ch, best, best_rank = f[1], None, 9
            for raw in f[2:]:
                m = re.search(r'\[([A-Z]+)\]$', raw)
                tag = m.group(1) if m else ''
                s = (raw[:m.start()] if m else raw).strip()
                if not s or s == ch:
                    continue
                rank = 0 if (not tag or 'T' in tag or 'H' in tag) else 1
                if rank < best_rank:
                    best, best_rank = s, rank
            if best and ch not in out:
                out[ch] = best
    for ch, s in IDS_EXTRA.items():
        out.setdefault(ch, s)
    return out


def parse(s, i=0):
    """前綴式 IDS -> (node, 下一位置)。node 係 (運算子, [子節點]) 或者單字。"""
    if i >= len(s):
        return None, i
    c = s[i]
    if ord(c) in OPS:
        kids = []
        i += 1
        for _ in range(OPS[ord(c)]):
            k, i = parse(s, i)
            if k is None:
                return None, i
            kids.append(k)
        return (c, kids), i
    if c == '&':                      # &CDP-8CA1; 之類，冇對應字形
        j = s.find(';', i)
        return (None, len(s)) if j < 0 else (s[i:j + 1], j + 1)
    return (c, i + 1) if is_comp(c) else (None, len(s))


def unparse(node):
    return node if isinstance(node, str) else node[0] + ''.join(unparse(k) for k in node[1])


def _flatten(node, depth):
    """拆到最散嘅部件表；depth 限制遞歸層數。"""
    if isinstance(node, str):
        return [node] if is_comp(node) else None
    if depth <= 0:
        return None
    out = []
    for k in node[1]:
        sub = _flatten(k, depth - 1)
        if sub is None:
            return None
        out.extend(sub)
    return out


# IDS 資料入面同一個字形有幾種寫法（「漢」用廿、「𦰩」用艹），查對照嗰陣當佢哋一樣。
_VARIANTS = {'艸': '艹', '\u2ebe': '艹', '\u2ebf': '艹', '\u2ec0': '艹', '廿': '艹',
             '辵': '辶', '\u2ecc': '辶', '\u2ecd': '辶', '\u2ece': '辶',
             '\u2ea3': '灬', '\u2ebc': '月', '\u2ea1': '氵', '\u2e98': '扌',
             '\u2ea9': '王', '\u2ea8': '犭'}


def _norm(s):
    return ''.join(_VARIANTS.get(c, c) for c in s)


def reverse_ids(ids, codes):
    """IDS 字串 -> 字，用嚟將 ⿻日乚 咁嘅子結構收返做「电」。有碼嘅字優先。"""
    out = {}
    for ch, s in ids.items():
        key = (0 if ch in codes else 1, ord(ch))
        k = _norm(s)
        if k not in out or key < out[k][0]:
            out[k] = (key, ch)
    return {s: v[1] for s, v in out.items()}


class Parts:
    """由 IDS 砌出幾種部件切法，由「最貼近倉頡點睇」到「最散」。"""

    def __init__(self, ids, codes):
        self.ids, self.codes = ids, codes
        self.rev = reverse_ids(ids, codes)
        self.cache = {}

    def __call__(self, ch):
        v = self.cache.get(ch)
        if v is None:
            v = self.cache[ch] = self._build(ch)
        return v

    def _build(self, ch):
        s = self.ids.get(ch)
        if not s:
            return []
        node, _ = parse(s)
        if not isinstance(node, tuple):
            return []
        out = []
        for cand in (self._reduce(node, ch), self._semi(node, ch),
                     self._deep(node, ch), _flatten(node, 3)):
            if cand and 2 <= len(cand) <= 5 and cand not in out:
                out.append(cand)
        return out

    def _reduce(self, node, ch):
        """子結構收做單字（⿱雨⿻日乚 -> 雨 电）。"""
        out = []
        for k in node[1]:
            if isinstance(k, str):
                if not is_comp(k):
                    return None
                out.append(k)
            else:
                c = self.rev.get(_norm(unparse(k)))
                if not c or c == ch:
                    return None
                out.append(c)
        return out

    def _deep(self, node, ch):
        """連部件本身都再拆一層（意 ⿱音心 -> 立 日 心）。"""
        out = []
        for k in node[1]:
            if isinstance(k, str):
                if not is_comp(k):
                    return None
                sub = self.ids.get(k)
                kn = parse(sub)[0] if sub else None
                f = _flatten(kn, 1) if isinstance(kn, tuple) else None
                out.extend(f or [k])
            else:
                f = _flatten(k, 2)
                if not f:
                    return None
                out.extend(f)
            if len(out) > 5:
                return None
        return out

    def _semi(self, node, ch):
        """收唔到做單字嘅子結構就拆多一層。"""
        out = []
        for k in node[1]:
            if isinstance(k, str):
                if not is_comp(k):
                    return None
                out.append(k)
                continue
            f = _flatten(k, 2)
            if not f:
                return None
            out.extend(f)
        return out


# --- 取碼形式 ---------------------------------------------------------------
# label: F 全碼、H 首尾、T 首次尾、D 首次、S 首碼、E 尾碼、L 部件碼（學返嚟嘅）
QUALITY = {'F': 6, 'H': 6, 'T': 6, 'L': 6, 'S': 3, 'D': 2, 'E': 1}
def forms(x, head):
    """一個部件（本身碼為 x）可以貢獻嘅碼段 -> (label, 分數)。"""
    n, out = len(x), {}
    def add(seg, label, sc):
        if seg and (seg not in out or out[seg][1] < sc):
            out[seg] = (label, sc)
    if head:
        add(x if n == 1 else x[0] + x[-1], 'F' if n == 1 else 'H', 6)
    else:
        if n <= 3:
            add(x, 'F', 6)
        else:
            add(x[0] + x[1] + x[-1], 'T', 6)
        if n >= 2:
            add(x[0] + x[-1], 'H', 5)
    add(x[0], 'S', 3)
    if n >= 2:
        add(x[0] + x[1], 'D', 2)
    add(x[-1], 'E', 1)
    return out


class Aligner:
    def __init__(self, codes):
        self.codes = codes                       # 部件 -> 本身嘅碼
        self.learned = ({}, {})                  # (字首, 字身) 部件 -> {碼段}
        self._cache = {}

    def cand(self, comp, head):
        key = (comp, head)
        c = self._cache.get(key)
        if c is None:
            x = self.codes.get(comp)
            c = dict(forms(x, head)) if x else {}
            for seg in sorted(self.learned[0 if head else 1].get(comp, ())):
                c.setdefault(seg, ('L', 7))  # 有直接規則可解釋嘅取碼，保留原來標記
            self._cache[key] = c
        return c

    def align(self, code, comps):
        """切得啱就返回 (分數, [(部件, 碼段, label)])，分數最高嗰個。"""
        n, best = len(comps), None
        def rec(i, pos, acc, score):
            nonlocal best
            if i == n:
                if pos == len(code) and (best is None or score > best[0]):
                    best = (score, list(acc))
                return
            for seg, (label, sc) in self.cand(comps[i], i == 0).items():
                if code.startswith(seg, pos):
                    acc.append((comps[i], seg, label))
                    rec(i + 1, pos + len(seg), acc, score + sc)
                    acc.pop()
        rec(0, 0, [], 0)
        return best

    def infer(self, code, comps):
        """淨係一個部件未知嗰陣，反推佢貢獻嘅碼段 -> (部件, 是否字首, 碼段)。"""
        n = len(comps)
        hits = []
        for free in range(n):
            def rec(i, pos, seg_free):
                if i == n:
                    if pos == len(code) and seg_free:
                        hits.append((comps[free], free == 0, seg_free))
                    return
                if i == free:
                    for L in (1, 2, 3):
                        if pos + L <= len(code):
                            rec(i + 1, pos + L, code[pos:pos + L])
                    return
                for seg in self.cand(comps[i], i == 0):
                    if code.startswith(seg, pos):
                        rec(i + 1, pos + len(seg), seg_free)
            rec(0, 0, '')
            if len(hits) > 4:
                return None
        # 所有可能都指向同一個答案先算數
        if hits and len(set(hits)) == 1:
            return hits[0]
        return None


def _learn(al, items, rounds=4, min_votes=3, share=0.6):
    """反覆推斷部件喺字入面貢獻嘅碼（例如「亻」-> O、「艹」-> T）。"""
    for _ in range(rounds):
        votes = collections.defaultdict(collections.Counter)
        for code, lists in items:
            if any(al.align(code, p) for p in lists):
                continue
            for p in lists:
                g = al.infer(code, p)
                if g:
                    votes[(g[0], g[1])][g[2]] += 1
                    break
        added = 0
        for (comp, head), c in votes.items():
            tot = sum(c.values())
            for seg, k in c.most_common(2):
                if k >= min_votes and k / tot >= share:
                    tbl = al.learned[0 if head else 1].setdefault(comp, set())
                    if seg not in tbl:
                        tbl.add(seg)
                        added += 1
        al._cache.clear()
        if not added:
            break
    return al


def compute_splits(codes, all_codes, ids, verbose=False):
    """codes: {字: 主碼}；all_codes: {字: [全部碼]}。

    返回 {字: (運算子, 用嚟拆嘅碼, [(部件, 碼段, label)])}。
    主碼拆唔到嘅時候會試該字其他編碼（有啲字表收錄咗簡碼做主碼）。
    """
    parts = Parts(ids, codes)
    items = []
    for ch, code in codes.items():
        p = parts(ch)
        if p:
            items.append((code, p))
    al = _learn(Aligner(codes), items)

    out = {}
    for ch, code in codes.items():
        p = parts(ch)
        if not p:
            continue
        op = parse(ids[ch])[0][0]
        tries = [code] + sorted(
            (c for c in all_codes.get(ch, ()) if c != code and not c.startswith(('x', 'z'))),
            key=lambda c: -len(c))
        best = None
        for c in tries:
            bonus = 0.75 if c == code else 0.0
            for pl in p:
                a = al.align(c, pl)
                if not a:
                    continue
                # 揀最「正路」嗰個拆法：取碼形式愈標準愈好，部件愈少愈好
                q = (sum(QUALITY[l] for _, _, l in a[1]) / len(a[1])
                     + bonus - 0.05 * len(a[1]))
                if best is None or q > best[0]:
                    best = (q, c, a[1])
        if best:
            _, answer, parts_used = best
            # Only break a regional tie when the *same* components can explain
            # the preferred teaching form directly. Keep a better long-form
            # explanation for abbreviated primary answers such as 練 and 哥.
            if answer != code and len(answer) == len(code):
                preferred = al.align(code, [ch for ch, _, _ in parts_used])
                if preferred and all(label != 'L' for _, _, label in preferred[1]):
                    answer, parts_used = code, preferred[1]
            out[ch] = (op, answer, parts_used)
    if verbose:
        print('  可拆解 %d / %d 字' % (len(out), len(codes)))
    return out


def pack(parts):
    """[(部件, 碼段, label)] -> 緊湊字串，每個部件三個字元：部件 + 碼段長度 + label。"""
    return ''.join('%s%d%s' % (c, len(s), l) for c, s, l in parts)


def generated_splits(rows, ids, verbose=False):
    """Generate the same splits for a staged build and an existing user bundle.

    Rows start with cp, cj3, cj5, p3 and p5 in code point order. Input-only
    compatibility aliases must never become a teaching decomposition.
    """
    aliases = {ch: alias for ch, _, alias in ALIASES}
    splits = {}
    for gen, pi, ai in ((3, 3, 1), (5, 4, 2)):
        primary = {chr(r[0]): r[pi] for r in rows if r[pi] and not r[pi].startswith(('x', 'z'))}
        allcodes = {chr(r[0]): r[ai].split() for r in rows}
        if gen == 3:
            for ch, alias in aliases.items():
                if alias in allcodes.get(ch, ()):
                    allcodes[ch].remove(alias)
        splits[gen] = {ch: (op, code, pack(parts)) for ch, (op, code, parts) in
                       compute_splits(primary, allcodes, ids, verbose=verbose).items()}
    return splits


def split_records(splits):
    """Store a shared decomposition once under generation zero."""
    for ch, value in splits[5].items():
        yield (ord(ch), 0 if splits[3].get(ch) == value else 5, *value)
    for ch, value in splits[3].items():
        if splits[5].get(ch) != value:
            yield (ord(ch), 3, *value)
