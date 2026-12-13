package com.cangjie.practice.data

/** 倉頡輔助字形（輔根）資料：字形本體、字例與說明。
 *  字例同說明改編自維基教科書《倉頡輸入法／輔助字形》（CC BY-SA），加入常用偏旁名稱；
 *  [glyphs] 係字形本體嘅 id，路徑資料喺 [CJ_GLYPH_PATHS]；
 *  [desc] 入面嘅 `{a0}` 係字形參照，用 [com.cangjie.practice.ui.AuxDesc] 畫。 */
data class AuxShape(
    val glyphs: List<String>,
    val examples: List<String>,
    val desc: String,
    val fifthOnly: Boolean = false
) {
    /** Only show characters whose displayed code actually contains this key in the selected generation. */
    fun examplesFor(key: Char, codes: Map<String, String>): List<String> =
        examples.filter { key.lowercaseChar() in codes[it].orEmpty() }
}

val AUX_SHAPES: Map<Char, List<AuxShape>> = mapOf(
    'A' to listOf(
        AuxShape(listOf("a0", "a1", "a2"), listOf("明", "早", "良", "書", "冒"), "「{a0}」可寫成較扁的「曰」。中間的一橫可接到右邊，也可留空。"),
        AuxShape(listOf("a3"), listOf("巴", "眉", "色", "免", "象"), "把「{a0}」轉 90 度，中間的一橫變成一豎。"),
    ),
    'B' to listOf(
        AuxShape(listOf("b0", "b1", "b2", "b3", "b4", "b5", "b6"), listOf("朋", "朕", "肝", "胃", "目", "助"), "「{b0}」可寫成肉月旁，內部兩筆的方向略有不同。"),
        AuxShape(listOf("b9", "b7", "b10", "b8"), listOf("用", "同", "禺", "奧", "皿"), "「{b0}」或「{b3}」的外框，常見於「冂」（同字框）。"),
        AuxShape(listOf("b11"), listOf("冠", "罕", "骨", "旁", "雷"), "「冖」（禿寶蓋）是較扁的「{b8}」，上方沒有點。"),
        AuxShape(listOf("b19", "b20"), listOf("冎", "渦", "骨", "體"), "「{b8}」內再疊一個小框，見「骨」的上半部。"),
        AuxShape(listOf("b12", "b14", "b23", "b13", "b15"), listOf("望", "亙", "炙", "然", "豹"), "斜「{b0}」形。"),
        AuxShape(listOf("b16", "b17"), listOf("愛", "采", "受", "溪", "菜"), "「爫」（爪字頭）是「{b15}」的變形。"),
    ),
    'C' to listOf(
        AuxShape(listOf("c0", "c1"), listOf("銀", "銅", "鏡", "淦", "鑒", "劉"), "「{c0}」也可寫成較窄的「釒」（金字旁）。"),
        AuxShape(listOf("c2"), listOf("丫", "弟", "业", "僕", "尞"), "「丷」像「{c0}」下方的兩點。"),
        AuxShape(listOf("c3", "c4", "c5"), listOf("只", "分", "谷", "亦", "扒", "巷"), "「八」像倒轉的「{c2}」，兩筆向外分開。"),
        AuxShape(listOf("c6", "c9"), listOf("四", "西", "空", "詹", "沿"), "「{c3}」的變形。"),
    ),
    'D' to listOf(
        AuxShape(listOf("d0", "d1", "d2", "d7"), listOf("林", "校", "來", "困", "相", "茶", "东"), "「{d0}」作木字旁時，右下的捺常縮成點。"),
        AuxShape(listOf("d3", "d4"), listOf("才", "子", "乎", "爭", "孩"), "取「{d7}」的主幹，保留橫和豎鉤。"),
        AuxShape(listOf("d5", "d6"), listOf("皮", "也", "五", "韋", "決"), "「{d3}」90度躺臥。"),
    ),
    'E' to listOf(
        AuxShape(listOf("e0", "e1"), listOf("冰", "永", "丞", "踏", "氹"), "「{e0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("e3", "e4", "e5"), listOf("取", "支", "叉", "各", "及", "厦"), "「又」像「{e0}」左右兩邊的筆畫交疊。作部件時取水，單獨輸入「又」取弓大。"),
        AuxShape(listOf("e2"), listOf("江", "河", "清", "沿", "溪", "塗", "衍", "匯"), "「氵」（三點水）是「{e0}」作左偏旁的寫法。"),
        AuxShape(listOf("e7", "e6", "e8"), listOf("求", "錄", "康", "黎", "鰥"), "「{e0}」字底的形狀。"),
        AuxShape(listOf("e9"), listOf("犀", "遲", "屬", "矚", "皐"), "「{e8}」的變形。（五代新增）", fifthOnly = true),
    ),
    'F' to listOf(
        AuxShape(listOf("f0", "f1"), listOf("灰", "秋", "焚", "灶", "炎"), "「{f0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("f2"), listOf("照", "煮", "點", "鯉", "鳥", "盡", "駒"), "「灬」（四點底、四點火）是「{f0}」作字底的寫法。"),
        AuxShape(listOf("f3", "f5", "f7"), listOf("絲", "係", "平", "尚", "示"), "「{f2}」少一點，常見於「小」和「⺌」形。「{f5}」也像「{f0}」的上半部。"),
        AuxShape(listOf("f4", "f6"), listOf("米", "桜", "覚", "戦", "佥"), "「{f3}」或「{f5}」倒轉的形狀。「米」先取火，再取木。"),
        AuxShape(listOf("f8", "f9", "f11"), listOf("不", "祈", "否", "社"), "「{f5}」的衍生形。"),
    ),
    'G' to listOf(
        AuxShape(listOf("g0", "g1"), listOf("走", "再", "里", "球", "動"), "「{g0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("g2", "g3"), listOf("仕", "吉", "志", "款", "樹", "壻"), "「士」上橫較長。作部件時取土，例如「仕」取人土。單獨輸入「士」取十一。"),
    ),
    'H' to listOf(
        AuxShape(listOf("h0", "h1"), listOf("筆", "箱", "答", "竺", "簡", "符", "噬"), "「{h0}」也可寫成竹字頭「⺮」。"),
        AuxShape(listOf("h2", "h3", "h4", "h5"), listOf("乃", "亢", "牛", "白", "千"), "「丿」是「{h0}」的首筆。長撇、短撇都可取竹。"),
        AuxShape(listOf("h6"), listOf("斤", "后", "反", "爪", "析", "爬"), "「{h5}」下接一撇，例如「斤」左上方的形狀。"),
    ),
    'I' to listOf(
        AuxShape(listOf("i0"), listOf("戒", "戚", "越", "幾", "我"), "「{i0}」的原形。"),
        AuxShape(listOf("i1", "i4"), listOf("冰", "冷", "尤", "社", "之"), "「丶」是「{i0}」最上面的一點。「冫」（兩點水）取戈一，第一筆是點。"),
        AuxShape(listOf("i2"), listOf("店", "府", "庫", "廁", "廈", "鷓", "渡"), "「广」（廣字頭）由「{i4}」向下延伸，頂上有一點。"),
        AuxShape(listOf("i3"), listOf("台", "去", "糸", "充", "芸"), "「厶」（私字旁）由「{i1}」向左延伸。"),
    ),
    'J' to listOf(
        AuxShape(listOf("j0", "j1", "j3"), listOf("古", "車", "哉", "辦", "刊"), "「{j0}」的原形，橫豎相「交」之形。包括書法上爲美化而輕微左撇者。"),
        AuxShape(listOf("j2"), listOf("字", "家", "安", "宋", "空", "佇", "萱"), "「宀」（寶蓋頭）上方有一點，左右兩端向下。"),
    ),
    'K' to listOf(
        AuxShape(listOf("k0", "k1", "k11"), listOf("爽", "淹", "器", "決", "奇"), "「{k0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("k2"), listOf("右", "力", "九", "老", "希"), "「{k0}」的左上角。"),
        AuxShape(listOf("k4", "k5"), listOf("文", "父", "丈", "希", "敎"), "「乂」是撇捺交叉的形狀。"),
        AuxShape(listOf("k3"), listOf("病", "痛", "痊", "痴", "嫉"), "「疒」（病字旁）由「{k2}」衍生。"),
    ),
    'L' to listOf(
        AuxShape(listOf("l0"), listOf("忠", "仲", "史", "事", "虫"), "「{l0}」的原形。"),
        AuxShape(listOf("l1", "l2"), listOf("引", "川", "介", "亦", "冘"), "「丨」是「{l0}」中間的一豎，手寫時可略向左斜。"),
        AuxShape(listOf("l3", "l4", "l5"), listOf("書", "盡", "事", "唐", "庚"), "「{l0}」的變形，上下皆豎。或輕微改變筆形。"),
        AuxShape(listOf("l6"), listOf("衫", "補", "褲", "被", "裇", "襪"), "「衤」（衣字旁）是「{l3}」的變形，右下有兩筆。"),
    ),
    'M' to listOf(
        AuxShape(listOf("m0"), listOf("旦", "低", "天", "不", "合"), "「{m0}」的原形，「橫」形。"),
        AuxShape(listOf("m1", "m6"), listOf("刁", "冰", "冷", "匀", "羽", "劃"), "「{m0}」向右上提。「冫」（兩點水）取戈一，第二筆是提。"),
        AuxShape(listOf("m2"), listOf("原", "歷", "危", "釐"), "「厂」（廠字頭）由「{m0}」左端向下延伸。"),
        AuxShape(listOf("m3"), listOf("石", "百", "豚", "光", "狀"), "「{m2}」的變形。"),
        AuxShape(listOf("m4", "m5"), listOf("江", "左", "空", "巫", "丘", "哥", "功"), "「工」形由「{m0}」向下延伸。作部件時取一，單獨輸入「工」取一中一。"),
    ),
    'N' to listOf(
        AuxShape(listOf("n0"), listOf("弦", "窮", "疆", "弟", "夷"), "「{n0}」的原形。"),
        AuxShape(listOf("n1"), listOf("丁", "了", "予", "到", "赤"), "「亅」是「{n0}」末尾的豎鉤。"),
        AuxShape(listOf("n2", "n3", "n12", "n11"), listOf("乃", "承", "今", "丑", "吳"), "橫「鉤」形，「{n1}」90度躺臥，「{n0}」的首筆。或輕微改變筆形。"),
        AuxShape(listOf("n4", "n5"), listOf("你", "色", "角", "欠", "久", "夕"), "「{n2}」左端加一撇，形成「⺈」或較斜的「{n5}」。"),
        AuxShape(listOf("n7", "n8", "n9", "n10"), listOf("乞", "亢", "役", "飛", "佩"), "「{n2}」向下衍生。"),
    ),
    'O' to listOf(
        AuxShape(listOf("o0", "o2", "o3", "o4", "o5"), listOf("走", "以", "舍", "內", "陝"), "「{o0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("o6"), listOf("氣", "海", "知", "攻", "御"), "「{o0}」的末筆變形。"),
        AuxShape(listOf("o7", "o8"), listOf("你", "他", "休", "仁", "信", "確", "眾", "丘", "岳"), "「亻」（單人旁、企人邊）是「{o0}」作左偏旁的寫法。"),
        AuxShape(listOf("o9", "o10"), listOf("啄", "象", "飞", "飛", "兆"), "「{o0}」的右邊。或輕微改變筆形。"),
        AuxShape(listOf("o11", "o12", "o13", "o14"), listOf("尺", "夫", "規", "迭", "之"), "「{o0}」的末筆。包括書法上讓右縮點者。"),
    ),
    'P' to listOf(
        AuxShape(listOf("p0"), listOf("思", "沁", "悶", "寧", "必"), "「{p0}」的原形。"),
        AuxShape(listOf("p1"), listOf("快", "忙", "怕", "怡", "恆", "慳", "筷"), "「忄」（豎心旁）是「{p0}」作左偏旁的寫法。"),
        AuxShape(listOf("p2", "p3"), listOf("恭", "慕", "忝", "添", "隳"), "「{p0}」作字底時可寫成「⺗」。"),
        AuxShape(listOf("p4", "p5", "p6", "p7", "p8", "p9"), listOf("旨", "老", "化", "屯", "頃"), "取「{p0}」的中央形。或輕微改變筆形。"),
        AuxShape(listOf("p10", "p11", "p12"), listOf("託", "虐", "也", "世", "切"), "「{p7}」的變形。"),
        AuxShape(listOf("p13", "p14"), listOf("代", "民", "低", "式", "曳"), "「{p10}」的變形。"),
        AuxShape(listOf("p15", "p17", "p16"), listOf("包", "勿", "狗", "砲", "渴", "鸟", "象"), "「勹」（包字頭）像倒轉的「{p0}」中央部分。"),
    ),
    'Q' to listOf(
        AuxShape(listOf("q0"), listOf("拿", "拳", "舉", "掰", "擧", "挙", "罉"), "「{q0}」的原形。"),
        AuxShape(listOf("q1"), listOf("打", "找", "拍", "抱", "浙", "誓", "我"), "「扌」（提手旁）是「{q0}」作左偏旁的寫法。"),
        AuxShape(listOf("q2", "q3", "q4", "q9"), listOf("清", "淸", "承", "羊", "耘", "扥"), "「{q0}」的主幹，常見於「青」的上方。"),
        AuxShape(listOf("q5", "q6"), listOf("夫", "那", "专", "看"), "「{q3}」的變形。或輕微改變筆形。"),
        AuxShape(listOf("q7", "q8"), listOf("降", "韋", "桀", "年", "鵇"), "「{q3}」的變形。或輕微改變筆形。"),
    ),
    'R' to listOf(
        AuxShape(listOf("r0"), listOf("回", "品", "吹", "石", "區", "巳", "官"), "「{r0}」框內留空，例如「回」內部的小口。"),
    ),
    'S' to listOf(
        AuxShape(listOf("s0", "s1"), listOf("尺", "局", "旎", "戶", "房"), "「{s0}」的原形。"),
        AuxShape(listOf("s2"), listOf("己", "巨", "彗", "尹", "刍"), "「側」形，「{s1}」的上半部。"),
        AuxShape(listOf("s3", "s4", "s5"), listOf("司", "局", "成", "豕"), "「{s2}」的末尾縮短。或輕微改變筆形。"),
        AuxShape(listOf("s6", "s7", "s8"), listOf("臣", "虐", "姬", "區", "巨"), "「匚」像反轉的「{s2}」，向右開口。"),
        AuxShape(listOf("s9", "s10"), listOf("耳", "耶", "長", "套", "髮"), "「{s6}」的半累增式衍生形，有如在形塊當中疊着半個重影。"),
        AuxShape(listOf("s11"), listOf("乍", "非", "假", "面"), "「{s6}」的豎筆上下延伸。（五代新增）", fifthOnly = true),
    ),
    'T' to listOf(
        AuxShape(listOf("t0"), listOf("甘", "庶", "燕", "革", "難"), "「{t0}」的原形。"),
        AuxShape(listOf("t1", "t2"), listOf("昔", "共", "其", "典", "畢"), "「{t0}」的末筆伸長。或輕微改變筆形。"),
        AuxShape(listOf("t3", "t4", "t5", "t6", "t7", "t8", "t9"), listOf("花", "草", "茶", "葉", "曲", "雚", "卅", "卉"), "「{t0}」的主幹，左右並列。常見於「艹」（草字頭）。"),
        AuxShape(listOf("t10", "t11"), listOf("虛", "聯", "關"), "「{t6}」的變形。"),
        AuxShape(listOf("t12", "t15"), listOf("业", "虚", "並", "皿", "卹"), "「{t1}」的主幹。"),
        AuxShape(listOf("t13", "t16"), listOf("豆", "益", "立", "并", "站"), "「{t12}」的變形。"),
    ),
    'U' to listOf(
        AuxShape(listOf("u0"), listOf("仙", "茁", "崑", "幽", "峽"), "「{u0}」的原形。"),
        AuxShape(listOf("u1"), listOf("齒", "凶", "目", "息", "画"), "「凵」是「{u0}」向上開口的外框。"),
        AuxShape(listOf("u2", "u5"), listOf("孔", "光", "己", "輝", "改"), "「{u1}」的末尾縮短。包括書法上讓右屈鉤者。"),
        AuxShape(listOf("u3", "u4"), listOf("出", "嗤", "艸", "逆", "朔", "芻"), "「屮」像中間一豎伸長的「{u0}」。"),
    ),
    'V' to listOf(
        AuxShape(listOf("v0", "v1"), listOf("汝", "娶", "好", "魏", "威"), "「{v0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("v2", "v3", "v4"), listOf("巡", "兪", "糸", "互", "彔"), "「{v0}」的主幹，像「巛」中的一筆。"),
        AuxShape(listOf("v5", "v6"), listOf("県", "吳", "亡", "曷", "甚"), "「{v2}」改變角度。"),
        AuxShape(listOf("v7", "v8"), listOf("收", "以", "氏", "民", "瓜"), "「{v4}」改變角度。"),
        AuxShape(listOf("v9"), listOf("鼠", "鼬", "巤", "獵", "邋"), "把「{v7}」打斜。"),
        AuxShape(listOf("v10"), listOf("很", "展", "衣", "衷", "表"), "「{v7}」向右衍生。"),
    ),
    'W' to listOf(
        AuxShape(listOf("w0"), listOf("畦", "車", "畢", "宙", "伸"), "「{w0}」的原形。"),
        AuxShape(listOf("w1", "w2"), listOf("回", "困", "國", "園", "罪", "黑", "衰", "貫"), "「囗」（大口框）是「{w0}」的外框，裏面包着其他部分，例如「回」外面的大框。"),
        AuxShape(listOf("w3"), listOf("母", "毋", "海", "莓"), "「{w1}」的變形。"),
    ),
    'Y' to listOf(
        AuxShape(listOf("y0", "y1"), listOf("下", "外", "上", "卡", "正"), "「{y0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("y2", "y3", "y4", "y5"), listOf("充", "文", "亡", "母", "言"), "「{y0}」或「{y1}」轉 90 度，常見於「亠」形。"),
        AuxShape(listOf("y6"), listOf("斗", "於", "冬", "尽"), "把「{y3}」的橫縮成點。"),
        AuxShape(listOf("y7", "y8", "y11"), listOf("近", "這", "連", "過", "追", "逆", "巡", "漣"), "「辶」（走之底、走之旁）由「{y6}」向下延伸。"),
    ),
)

private val THIRD_SHAPES = AUX_SHAPES.mapValues { (_, shapes) -> shapes.filterNot { it.fifthOnly } }

/** The two additional 水 / 尸 variants are specific to the fifth generation. */
fun auxiliaryShapes(generation: Int): Map<Char, List<AuxShape>> =
    if (generation == 3) THIRD_SHAPES else AUX_SHAPES

/** X and Z can occur in the installed code tables. Neither has a regular auxiliary shape. */
internal val SPECIAL_KEY_EXAMPLES = mapOf(
    'X' to listOf("身", "臼", "齊", "龜", "兼", "興", "慶", "鹿", "陷"),
    'Z' to listOf("𠄏", "𢨋", "𨞰")
)

internal data class RadicalMatch(val key: Char, val number: Int, val shape: AuxShape?)

// Ignore image markup such as {a0} when searching the visible descriptions.
private val glyphReference = Regex("""\{[a-z]\d+\}""")

internal fun findRadicalGroups(
    query: String, shapes: Map<Char, List<AuxShape>>, codes: Map<String, String>
): List<RadicalMatch> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val key = q.singleOrNull()?.let {
        when (it) {
            in 'Ａ'..'Ｚ', in 'ａ'..'ｚ' -> (it.code - 0xFEE0).toChar()
            in 'a'..'z', in 'A'..'Z' -> it
            else -> Cangjie.keyOf(it)
        }?.uppercaseChar()
    }
    return buildList {
        for ((letter, groups) in shapes) {
            groups.forEachIndexed { index, shape ->
                if (letter == key || q in shape.examplesFor(letter, codes) ||
                    (key == null && q in glyphReference.replace(shape.desc, ""))
                ) add(RadicalMatch(letter, index + 1, shape))
            }
        }
        for ((letter, examples) in SPECIAL_KEY_EXAMPLES) {
            if (letter == key || (q in examples && letter.lowercaseChar() in codes[q].orEmpty())) {
                add(RadicalMatch(letter, 0, null))
            }
        }
    }.sortedByDescending { it.key == key }
}
