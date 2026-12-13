# -*- coding: utf-8 -*-
"""Unicode 漢字區塊表，build_db.py 用。
同 shared/src/jvmCommon/kotlin/com/cangjie/practice/data/UnicodeBlocks.kt 一定要保持一致。"""

# (起, 訖, 代號)。順序無所謂，block_of 會逐個試。
BLOCKS = [
    # 漢字本體
    (0x3400, 0x4DBF, 'ExtA'),
    (0x4E00, 0x9FFF, 'URO'),
    (0xF900, 0xFAFF, 'Compat'),
    (0x20000, 0x2A6DF, 'ExtB'),
    (0x2A700, 0x2B73F, 'ExtC'),
    (0x2B740, 0x2B81F, 'ExtD'),      # Unicode 18.0 喺尾加咗 U+2B81E
    (0x2B820, 0x2CEAF, 'ExtE'),
    (0x2CEB0, 0x2EBEF, 'ExtF'),
    (0x2EBF0, 0x2EE5F, 'ExtI'),
    (0x2F800, 0x2FA1F, 'CompatSupp'),
    (0x30000, 0x3134F, 'ExtG'),
    (0x31350, 0x323AF, 'ExtH'),
    (0x323B0, 0x3347F, 'ExtJ'),      # Unicode 17.0 新增（區塊範圍跟 Blocks.txt）
    # 漢字相關但唔係漢字本體：部首、筆畫、描述符
    (0x2E80, 0x2EFF, 'RadSupp'),
    (0x2F00, 0x2FDF, 'Kangxi'),
    (0x2FF0, 0x2FFF, 'IDC'),
    (0x31C0, 0x31EF, 'Strokes'),
]

# 只有呢啲區塊嘅字先算漢字，先會出題。其餘（部首、筆畫、假名、注音、
# 希臘字母、標點、數字符號…）碼表都有收，查得到，但唔會攞去練習。
HAN_BLOCKS = frozenset((
    'URO', 'ExtA', 'ExtB', 'ExtC', 'ExtD', 'ExtE', 'ExtF',
    'ExtG', 'ExtH', 'ExtI', 'ExtJ', 'Compat', 'CompatSupp',
))


def block_of(cp):
    for a, b, n in BLOCKS:
        if a <= cp <= b:
            return n
    return 'Other'


# UnicodeData.txt 18.0.0, excluding reserved code points inside Blocks.txt ranges.
HAN_RANGES = (
    (0x3400, 0x4DBF), (0x4E00, 0x9FFF), (0xF900, 0xFA6D), (0xFA70, 0xFAD9),
    (0x20000, 0x2A6DF), (0x2A700, 0x2B81E), (0x2B820, 0x2CEAD),
    (0x2CEB0, 0x2EBE0), (0x2EBF0, 0x2EE5D), (0x2F800, 0x2FA1D),
    (0x30000, 0x3134A), (0x31350, 0x33479),
)


def is_han(cp):
    return any(a <= cp <= b for a, b in HAN_RANGES)
