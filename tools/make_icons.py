#!/usr/bin/env python3
"""由字型抽「倉」字嘅輪廓，生成三個平台嘅圖標。

圖標本身好簡單：深綠底 + 米白色嘅「倉」（倉頡個「倉」）。以前係一堆 PNG，
點解要改做向量：

* 一份母版出曬三個平台 —— Android 嘅 adaptive icon（vector drawable）、
  Linux 嘅 PNG、Windows 嘅 ICO、macOS 嘅 ICNS，唔使逐個平台各畫一次。
* 「倉」字唔靠字型渲染 —— 同 `AuxGlyphs.kt` 嗰啲字形一樣，輪廓抽咗出嚟做路徑，
  邊部機都畫到一模一樣，唔會因為個系統冇襯線中文字型就變樣。

母版擺喺 `art/`，兩個都係 108 單位嘅 viewBox（Android adaptive icon 嘅單位）：

    art/icon.svg             整個圖標：圓角綠底 + 倉（Linux／Windows／macOS／舊版 Android 用）
    art/icon-foreground.svg  淨係個「倉」，透明底（Android adaptive icon 嘅前景層）

行法：

    python3 tools/make_icons.py

要有 Noto Serif CJK TC Bold（Debian／Ubuntu：`apt install fonts-noto-cjk`）。
呢隻字型就係本身個圖標用嗰隻，抽出嚟嘅輪廓同舊 PNG 對得返。
字型係 SIL OFL 1.1，OFL 准許攞字型嘅輪廓整圖案／商標，整出嚟嘅圖唔受 OFL 約束。
"""

from __future__ import annotations

import struct
import sys
from pathlib import Path

from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.statisticsPen import StatisticsPen
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTCollection, TTFont

ROOT = Path(__file__).resolve().parent.parent

# ---- 設計 --------------------------------------------------------------
# 全部尺寸都用 Android adaptive icon 嗰個 108 單位嘅畫布，其他平台按比例放大。

CHAR = "倉"
BG = "#0B3D3A"          # 深綠底
FG = "#F0ECDC"          # 米白色嘅字
CANVAS = 108.0          # 畫布
SAFE = 72.0             # adaptive icon 保證見到嗰個方框（108 − 兩邊各 18）
INK = 0.625             # 字身高度佔「圖標本體」幾多 —— 跟返舊圖標度返嚟嘅比例
RADIUS = 0.1875         # 圓角半徑佔本體幾多
OPTICAL = 0.5           # 視覺置中：由外框中心行向重心幾多成，嗰點先對準畫布中心（見 Glyph.placement）

# 圖標本體有兩種大細：滿版（Linux／Windows／舊版 Android，本體 = 成塊畫布）
# 同 adaptive icon 前景（本體 = 中間 72 單位嗰個安全框，四圍留白畀 launcher 裁）。
FULL_INK = CANVAS * INK          # 67.5
SAFE_INK = SAFE * INK            # 45 —— 對角線 63.6 < 66，安全圓入面擺得落
CORNER = CANVAS * RADIUS         # 20.25

FONT_CANDIDATES = [
    "/usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc",
    "/usr/share/fonts/opentype/noto/NotoSerifCJK-TC-Bold.otf",
    "/usr/local/share/fonts/NotoSerifCJK-Bold.ttc",
    str(Path.home() / ".fonts/NotoSerifCJK-Bold.ttc"),
]
FONT_FAMILY = "Noto Serif CJK TC"


# ---- 由字型攞返個字嘅輪廓 ------------------------------------------------

def load_font() -> tuple[TTFont, int, str]:
    """搵到隻字型，回傳 (font, ttc 入面第幾隻, 字型檔路徑)。"""
    for path in FONT_CANDIDATES:
        p = Path(path)
        if not p.exists():
            continue
        if p.suffix == ".ttc":
            for i, font in enumerate(TTCollection(str(p)).fonts):
                if font["name"].getDebugName(1) == FONT_FAMILY:
                    return font, i, str(p)
        else:
            return TTFont(str(p)), 0, str(p)
    sys.exit(
        f"搵唔到「{FONT_FAMILY}」。Debian／Ubuntu／Kali：sudo apt install fonts-noto-cjk\n"
        "或者將字型檔擺落 " + " 、".join(FONT_CANDIDATES)
    )


class Glyph:
    """一個字嘅輪廓、外框同重心。向量同點陣圖都經 [placement] 擺位，所以位置一模一樣。"""

    def __init__(self, font: TTFont):
        self.glyphs = font.getGlyphSet()
        self.upem = font["head"].unitsPerEm
        self.name = font.getBestCmap()[ord(CHAR)]
        bounds = BoundsPen(self.glyphs)
        self.glyphs[self.name].draw(bounds)
        self.x0, self.y0, self.x1, self.y1 = bounds.bounds
        stats = StatisticsPen(self.glyphs)
        self.glyphs[self.name].draw(stats)
        self.mx, self.my = stats.meanX, stats.meanY

    def placement(self, ink_height: float, cx: float, cy: float) -> tuple[float, float, float]:
        """字身高度撳做 `ink_height`、擺喺 (cx, cy) 嘅縮放同位移，回傳 (scale, tx, ty)：
        字型座標 (x, y) → 畫布 (scale·x + tx, ty − scale·y)。字型係 Y 向上，
        SVG、vector drawable 同 PIL 都係 Y 向下，所以 Y 要反轉。

        唔係淨係將外框置中：「倉」頂係個尖尖嘅人字頂，重嘅係下面嗰幾橫同口字，
        外框置中之後重心低咗 1.5／108，望落會沉。所以對準畫布中心嘅係「由外框中心
        行向重心 [OPTICAL] 咁多」嗰點 —— 成個字向上（同向左）拉返少少，上下望落先平均。
        """
        scale = ink_height / (self.y1 - self.y0)
        bx, by = (self.x0 + self.x1) / 2, (self.y0 + self.y1) / 2
        ox = bx + (self.mx - bx) * OPTICAL
        oy = by + (self.my - by) * OPTICAL
        return scale, cx - ox * scale, cy + oy * scale

    def path(self, ink_height: float, cx: float, cy: float, digits: int = 3) -> str:
        """條 SVG 路徑，大細同位置見 [placement]。"""
        scale, tx, ty = self.placement(ink_height, cx, cy)
        fmt = lambda v: f"{round(v, digits):g}"  # noqa: E731
        svg = SVGPathPen(self.glyphs, ntos=fmt)
        self.glyphs[self.name].draw(TransformPen(svg, (scale, 0, 0, -scale, tx, ty)))
        return svg.getCommands()


# ---- 母版 SVG ------------------------------------------------------------

HEAD = (
    '<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" '
    'width="108" height="108" role="img" aria-label="倉頡練習">\n'
    "  <title>倉頡練習</title>\n"
    "  <!-- 由 tools/make_icons.py 生成，唔好手改。「倉」字輪廓源自 Noto Serif CJK TC Bold（SIL OFL 1.1）。 -->\n"
)


def write_svgs(glyph: Glyph) -> tuple[str, str]:
    full = glyph.path(FULL_INK, CANVAS / 2, CANVAS / 2)
    fore = glyph.path(SAFE_INK, CANVAS / 2, CANVAS / 2)

    art = ROOT / "art"
    art.mkdir(exist_ok=True)
    (art / "icon.svg").write_text(
        HEAD
        + f'  <rect width="108" height="108" rx="{CORNER:g}" ry="{CORNER:g}" fill="{BG}"/>\n'
        + f'  <path fill="{FG}" d="{full}"/>\n</svg>\n',
        encoding="utf-8",
    )
    (art / "icon-foreground.svg").write_text(
        HEAD + f'  <path fill="{FG}" d="{fore}"/>\n</svg>\n', encoding="utf-8"
    )
    print(f"art/icon.svg、art/icon-foreground.svg（路徑 {len(full)}／{len(fore)} 字元）")
    return full, fore


# ---- Android ------------------------------------------------------------

def write_android(fore: str) -> None:
    """Adaptive icon 用向量：前景一個 path、背景一隻色、單色層照用前景。"""
    res = ROOT / "app/src/main/res"
    (res / "drawable").mkdir(exist_ok=True)
    (res / "drawable/ic_launcher_foreground.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n'
        "<!-- 由 tools/make_icons.py 生成（母版：art/icon-foreground.svg），唔好手改 -->\n"
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="108dp"\n'
        '    android:height="108dp"\n'
        '    android:viewportWidth="108"\n'
        '    android:viewportHeight="108">\n'
        f'    <path android:fillColor="{FG}" android:pathData="{fore}"/>\n'
        "</vector>\n",
        encoding="utf-8",
    )
    print("app/src/main/res/drawable/ic_launcher_foreground.xml")


# ---- 點陣圖 --------------------------------------------------------------

def rasterise(font_path: str, font_index: int, glyph: Glyph, size: int, supersample: int = 4):
    """畫個滿版嘅圓角綠底 + 倉。用 4 倍再縮返，邊位先夠滑。

    個字嘅大細同位置同向量版一樣由 [Glyph.placement] 計。以前用 PIL 嘅 anchor="mm"
    擺位 —— 嗰個係對準字型行高嘅中線，唔係個字實際嘅墨 ——「倉」成個低咗 3.6／108，
    桌面版同舊 Android 嘅圖標一睇就知唔置中，同 adaptive icon 又唔一樣。
    """
    from PIL import Image, ImageDraw, ImageFont

    n = size * supersample
    k = n / CANVAS                      # 畫布一個單位 = 幾多 pixel
    img = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    draw.rounded_rectangle([0, 0, n - 1, n - 1], radius=n * RADIUS, fill=BG)

    scale, tx, ty = glyph.placement(FULL_INK, CANVAS / 2, CANVAS / 2)
    # 字級（每 em 幾多 pixel）照縮放直接計，唔好四捨五入；anchor "ls" 就係字型座標 (0, 0)
    face = ImageFont.truetype(font_path, scale * k * glyph.upem, index=font_index)
    draw.text((tx * k, ty * k), CHAR, font=face, fill=FG, anchor="ls")

    return img.resize((size, size), Image.Resampling.LANCZOS)


# Android 舊版（API 24–25 冇 adaptive icon）仲係要 PNG
MIPMAPS = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
ICO_SIZES = [16, 24, 32, 48, 64, 128, 256]
# ICNS 每個 chunk 類型對應嘅邊長
ICNS_TYPES = {b"ic07": 128, b"ic08": 256, b"ic09": 512, b"ic11": 32, b"ic12": 64, b"ic13": 256}


def write_bitmaps(font_path: str, font_index: int, glyph: Glyph) -> None:
    from io import BytesIO

    res = ROOT / "app/src/main/res"
    for density, px in MIPMAPS.items():
        out = res / f"mipmap-{density}/ic_launcher.png"
        out.parent.mkdir(exist_ok=True)
        rasterise(font_path, font_index, glyph, px).save(out, optimize=True)
    print(f"app/src/main/res/mipmap-*/ic_launcher.png（{'、'.join(map(str, MIPMAPS.values()))}）")

    icons = ROOT / "desktop/icons"
    icons.mkdir(parents=True, exist_ok=True)
    big = rasterise(font_path, font_index, glyph, 1024)

    # Linux：jpackage 收 PNG；desktop 個窗口圖標都係攞呢個檔（見 desktop/build.gradle.kts）
    big.resize((512, 512), 1).save(icons / "icon.png", optimize=True)

    # Windows：一個 ICO 入面擺曬幾個尺寸，工作列同檔案總管各自揀啱嗰個
    big.resize((256, 256), 1).save(icons / "icon.ico", sizes=[(s, s) for s in ICO_SIZES])

    # macOS：ICNS 就係「icns」+ 總長度 + 一串「四字類型 + 長度 + PNG」
    chunks = b""
    for kind, px in sorted(ICNS_TYPES.items()):
        buf = BytesIO()
        big.resize((px, px), 1).save(buf, format="PNG", optimize=True)
        data = buf.getvalue()
        chunks += kind + struct.pack(">I", len(data) + 8) + data
    (icons / "icon.icns").write_bytes(b"icns" + struct.pack(">I", len(chunks) + 8) + chunks)

    print("desktop/icons/icon.png、icon.ico、icon.icns")


def main() -> None:
    font, index, path = load_font()
    print(f"字型：{path}（第 {index} 隻，{FONT_FAMILY}）")
    glyph = Glyph(font)
    _, fore = write_svgs(glyph)
    write_android(fore)
    write_bitmaps(path, index, glyph)


if __name__ == "__main__":
    main()
