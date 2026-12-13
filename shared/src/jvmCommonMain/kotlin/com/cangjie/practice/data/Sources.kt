package com.cangjie.practice.data

/**
 * 資料來源同授權，一份清單三個地方用：設定 →「資料來源與授權」頁、字卡底嘅出處標籤、README。
 *
 * 書目格式統一跟 **APA 第七版**：英文來源照原文；中文來源用中文版 APA 慣例
 * （作者（年份）。《題名》（版本）［類型］。出版者。網址），全形標點、書名用《》。
 * 網上資料集冇正式出版年嘅，寫「無日期」／n.d. 再加取用日期，唔自己作個年份出嚟。
 */
data class Source(
    /** 字卡出處標籤用嘅短名，例如「粵典」。 */
    val key: String,
    val group: SourceGroup,
    /** 完整書目（APA 7）。 */
    val citation: String,
    val url: String,
    val license: String,
    /** 呢個 App 攞佢嚟做乜、點用（例如「原文照搬」、「淨係排序」）。 */
    val usage: String,
    /** 授權要求一齊附上嘅告示（版權聲明、免責聲明、鳴謝名單），冇就空。 */
    val notice: String = ""
)

enum class SourceGroup(val title: String) {
    MEANING("字義、詞語"),
    STANDARD("字形標準"),
    READING("讀音"),
    CODE("碼表、拆碼、字根"),
    TEXT("文章"),
    FONT("字型"),
    RANKING("字頻與練習選字")
}

object Sources {

    /** 粵典授權第 1(b)(i) 條要求嘅英文版權告示、免責聲明同《特別鳴謝》名單，一字不改。 */
    private const val WORDSHK_NOTICE =
        "Copyright (c) 2015-2025, Hong Kong Lexicography Limited. All rights reserved.\n" +
            "You may be eligible for a license to use this work under the Non-Commercial " +
            "Open Data License.\n\n" +
            "THIS WORK IS PROVIDED BY THE AUTHORS AND/OR COPYRIGHT OWNERS ''AS IS'' AND ANY " +
            "EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED " +
            "WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE " +
            "DISCLAIMED. IN NO EVENT SHALL THE AUTHORS AND/OR COPYRIGHT OWNERS BE LIABLE FOR " +
            "ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES " +
            "(INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; " +
            "LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON " +
            "ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT " +
            "(INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS " +
            "WORK, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.\n\n" +
            "特別鳴謝（Credits List）：Hong Kong Cantonese Corpus (HKCanCor)、香港大學語言學系、" +
            "林璃蝶女士、Can Cheng、昭源字體 Chiron Fonts、劉擇明博士。\n\n" +
            "網站：https://words.hk/"

    val MOE = Source(
        key = "教育部",
        group = SourceGroup.MEANING,
        citation = "中華民國教育部（2015）。《重編國語辭典修訂本》（開放資料 2026 年 9 月 29 日版）［資料集］。" +
            "教育部國語辭典公眾授權網。",
        url = "https://dict.revised.moe.edu.tw/",
        license = "創用 CC 姓名標示－禁止改作 3.0 臺灣（CC BY-ND 3.0 TW）",
        usage = "台灣國語釋義（11,217 字）、單字與 22,431 個例詞的注音。保留原文和各條音讀。",
        notice = "中華民國教育部（Ministry of Education, R.O.C.）。《重編國語辭典修訂本》（版本編號：2015_20260929）網址：http://dict.revised.moe.edu.tw/\n" +
            "公眾授權使用說明隨程式附於 licenses/MOE-reviseddict_10312.pdf。"
    )

    val WORDSHK = Source(
        key = "粵典",
        group = SourceGroup.MEANING,
        citation = "Lau, C.-M., Chan, G. W.-Y., Tse, R. K.-W., & Chan, L. S.-Y. (2022). Words.hk: " +
            "A comprehensive Cantonese dictionary dataset with definitions, translations and " +
            "transliterated examples. In Proceedings of the Workshop on Dataset Creation for " +
            "Lower-Resourced Languages within the 13th Language Resources and Evaluation " +
            "Conference (pp. 53–62). European Language Resources Association. " +
            "https://aclanthology.org/2022.dclrl-1.7/",
        url = "https://words.hk/",
        license = "Non-Commercial Open Data License 1.0（僅限已公開條目，禁止商用及再授權）",
        usage = "只供舊版本資料出處辨識；本版本資料庫已移除非商用粵典字義及詞語。",
        notice = WORDSHK_NOTICE
    )

    val CEDICT = Source(
        key = "CC-CEDICT",
        group = SourceGroup.MEANING,
        citation = "MDBG. (2026). CC-CEDICT [Data set] (Release 2026-10-11). " +
            "https://www.mdbg.net/chinese/dictionary?page=cc-cedict（據 Denisowski, P. A. (1997). CEDICT.）",
        url = "https://cc-cedict.org/wiki/",
        license = "CC BY-SA 4.0（衍生詞語與英文資料同樣以 CC BY-SA 4.0 授權）",
        usage = "英文釋義（11,695 字，按讀音分）、詞語英文與拼音。部分字詞的注音由拼音轉寫，另行標示。"
    )

    val UNIHAN = Source(
        key = "Unihan",
        group = SourceGroup.MEANING,
        citation = "Unicode Consortium. (2026). Unicode Han Database (Unihan) (Version 18.0.0) [Data set]. " +
            "In Unicode Standard Annex #38. https://www.unicode.org/reports/tr38/",
        url = "https://www.unicode.org/charts/unihan.html",
        license = "Unicode License v3",
        usage = "精簡英文釋義、讀音、部首、筆畫、香港小學參考（kGradeLevel 引自 2001 年《朗文初級中文詞典》）、" +
            "繁簡對應、簡化字練習篩選（kTGH）及香港字形索引（kHKGlyph）。"
    )

    val CANTO_READINGS = Source(
        key = "CC-Canto",
        group = SourceGroup.READING,
        citation = "Pleco Software. (2015). CC-CEDICT Cantonese readings (Version 2015-09-23) [Data set]. " +
            "https://cantonese.org/download.html",
        url = "https://cantonese.org/",
        license = "CC BY-SA 3.0",
        usage = "CC-CEDICT 詞語的粵拼。"
    )

    val MOE_PINYIN = Source(
        key = "拼音對照表",
        group = SourceGroup.READING,
        citation = "中華民國教育部（2008）。《漢語拼音與通用拼音對照表》。",
        url = "https://crptransfer.moe.gov.tw/files/970918duizhao.pdf",
        license = "教育部版權所有（僅供查核）",
        usage = "拼音與注音對照，輕聲標法依《重編國語辭典修訂本》。"
    )

    val HK_GLYPH = Source(
        key = "字形表",
        group = SourceGroup.STANDARD,
        citation = "香港教育學院（2000）。《常用字字形表》（二零零零年修訂本）。香港教育學院。",
        url = "https://www.unicode.org/reports/tr38/#kHKGlyph",
        license = "透過 Unihan kHKGlyph 查核收字資料",
        usage = "香港《常用字字形表》收錄字形。"
    )

    val OPENCC = Source(
        key = "OpenCC",
        group = SourceGroup.STANDARD,
        citation = "BYVoid et al. (n.d.). OpenCC: Open Chinese Convert [Computer software]. " +
            "Retrieved September 2026, from https://github.com/BYVoid/OpenCC",
        url = "https://github.com/BYVoid/OpenCC",
        license = "Apache License 2.0",
        usage = "港台慣用字形對照（HKVariants、TWVariants 兩張表）：衛→衞、溫→温、着→著…"
    )

    val SUBTLEX = Source(
        key = "SUBTLEX-CH",
        group = SourceGroup.RANKING,
        citation = "Cai, Q., & Brysbaert, M. (2010). SUBTLEX-CH: Chinese word and character " +
            "frequencies based on film subtitles. PLOS ONE, 5(6), e10729. " +
            "https://doi.org/10.1371/journal.pone.0010729",
        url = "https://doi.org/10.1371/journal.pone.0010729",
        license = "論文採 CC BY 4.0，詞頻僅供排序",
        usage = "選詞及排序（普通話字幕語料）。"
    )

    val WORDSHK_FREQ = Source(
        key = "粵典詞頻",
        group = SourceGroup.RANKING,
        citation = "粵典 words.hk（2026）。《語料庫×詞表使用頻率》［資料集］。2026 年 12 月取用。",
        url = "https://words.hk/faiman/analysis/existingwordcount/",
        license = "公有領域",
        usage = "香港日常練習依單字頻數排序，缺單字時以含該字的最高詞頻估算。字典詞例另參考 SUBTLEX-CH。"
    )

    val all: List<Source> = listOf(
        MOE, CEDICT, UNIHAN,
        HK_GLYPH, OPENCC,
        CANTO_READINGS, MOE_PINYIN,
        Source(
            key = "Cangjie5", group = SourceGroup.CODE,
            citation = "Jackchows（2026）。Cangjie5 倉頡五代碼表。GitHub，版本 c9b64e7。",
            url = "https://github.com/Jackchows/Cangjie5/tree/c9b64e77951cba48bdfa5de8eaedd1a908666b9b",
            license = "MIT（完整告示隨發行包附上）", usage = "倉頡五代碼表。"
        ),
        Source(
            key = "Cangjie3-Plus", group = SourceGroup.CODE,
            citation = "Arthurmcarthur。倉頡三代補完計畫。GitHub，版本 26a3e71。",
            url = "https://github.com/Arthurmcarthur/Cangjie3-Plus/tree/26a3e71f6328ab3aa0505304803bb8d8092ee785",
            license = "MIT（完整告示隨發行包附上）", usage = "三代主表、補充表和「捏、撐」相容碼。U+2B81E 另沿用本程式補碼 ANO。"
        ),
        Source(
            key = "IDS", group = SourceGroup.CODE,
            citation = "CJKVI.（無日期）。cjkvi-ids：CHISE IDS 部件拆解資料［資料集］。GitHub。2026 年 10 月取用。",
            url = "https://github.com/cjkvi/cjkvi-ids",
            license = "GPL v2／CHISE 原始資料條件（詳見隨附授權及來源包）", usage = "拆碼用部件結構及推估讀音。"
        ),
        Source(
            key = "維基教科書", group = SourceGroup.CODE,
            citation = "維基教科書（無日期）。倉頡輸入法／輔助字形。2026 年 12 月核對。",
            url = "https://zh.wikibooks.org/wiki/倉頡輸入法/輔助字形",
            license = "CC BY-SA", usage = "輔助字形範例及說明。"
        ),
        Source(
            key = "Commons", group = SourceGroup.CODE,
            citation = "Cangjie6.（無日期）。Cjrm、Cjr5m［圖像］。維基共享資源。2026 年 9 至 12 月取用。",
            url = "https://commons.wikimedia.org/wiki/Category:Cangjie_input_method",
            license = "CC0", usage = "三代 215 幅。五代另有水、尸兩幅輔助字形。"
        ),
        Source(
            key = "維基文庫", group = SourceGroup.TEXT,
            citation = "維基文庫（無日期）。《千字文》、《百家姓》。2026 年 9 月取用。",
            url = "https://zh.wikisource.org/",
            license = "公有領域", usage = "文章練習的內建篇章。"
        ),
        Source(
            key = "Plangothic", group = SourceGroup.FONT,
            citation = "Plangothic Project.（2026）。Plangothic（V2.9.5795）［字型］。GitHub。",
            url = "https://github.com/Fitzgerald-Porthmouth-Koenigsegg/Plangothic_Project",
            license = "SIL Open Font License 1.1", usage = "補充罕用字、相容漢字及擴展 B 至 J 區字形。"
        ),
        Source(
            key = "Noto Sans", group = SourceGroup.FONT,
            citation = "Adobe & Google。Noto Sans CJK HK Regular 2.004。",
            url = "https://github.com/notofonts/noto-cjk/releases/tag/Sans2.004",
            license = "SIL Open Font License 1.1", usage = "繁體中文內文和港台地區字形。"
        ),
        Source(
            key = "Noto Serif", group = SourceGroup.FONT,
            citation = "Adobe & Google.（無日期）。Noto Serif CJK TC Bold［字型］。GitHub。",
            url = "https://github.com/notofonts/noto-cjk",
            license = "SIL Open Font License 1.1", usage = "應用程式圖示的「倉」字。"
        ),
        SUBTLEX, WORDSHK_FREQ,
        Source(
            key = "國教院", group = SourceGroup.RANKING,
            citation = "國家教育研究院（2025）。臺灣華語文語料庫《通用詞頻表》。",
            url = "https://coct.naer.edu.tw/page.jsp?ID=41",
            license = "CC BY 姓名標示，依原網站標示",
            usage = "書面語及口語的每百萬詞頻等權加總，轉為字頻，編選台灣日常與國小練習字。"
        ),
        Source(
            key = "國小字頻", group = SourceGroup.RANKING,
            citation = "教育部。《國小學童常用字詞調查報告》表一。",
            url = "https://language.moe.gov.tw/001/Upload/files/SITE_CONTENT/M0001/PRIMARY/shrest2-1.htm",
            license = "統計參考",
            usage = "與台灣日常語料排名按 3 比 1 加權編選國小參考字。分級由本程式編訂。"
        ),
        Source(
            key = "常用國字", group = SourceGroup.STANDARD,
            citation = "教育部。《常用國字標準字體表》。",
            url = "https://language.moe.gov.tw/material/info?m=9fe3ff5a-5a8c-4817-9e60-6337dd55a509",
            license = "收字查核", usage = "比對常用國字與國小選字。"
        ),
        Source(
            key = "異體字字典", group = SourceGroup.STANDARD,
            citation = "教育部（2024）。《異體字字典》。",
            url = "https://dict.variants.moe.edu.tw/",
            license = "參考查核", usage = "核對古字形、異體字及本義，說明由本程式另撰。"
        ),
        Source(
            key = "香港字形", group = SourceGroup.STANDARD,
            citation = "香港教育局。《常用字字形表》二零零七年重排本。",
            url = "https://www.edb.gov.hk/tc/curriculum-development/kla/chi-edu/resources/primary/lang/curriculum-materials.html",
            license = "參考查核", usage = "核對部分香港與台灣字形差異。小學分級另依 Unihan。"
        )
    )
}
