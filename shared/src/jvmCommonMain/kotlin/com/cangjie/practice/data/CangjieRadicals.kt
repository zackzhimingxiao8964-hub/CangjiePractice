package com.cangjie.practice.data

/** 倉頡輔助字形（輔根）資料：字形本體、字例與說明。
 *  字例同說明來自維基教科書《倉頡輸入法／輔助字形》（CC BY-SA）；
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
        AuxShape(listOf("a0", "a1", "a2"), listOf("明", "早", "良", "書", "冒"), "「{a0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("a3"), listOf("巴", "眉", "色", "免", "象"), "「{a0}」90度躺臥。"),
    ),
    'B' to listOf(
        AuxShape(listOf("b0", "b1", "b2", "b3", "b4", "b5", "b6"), listOf("朕", "肝", "胃", "目", "助"), "「{b0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("b9", "b7", "b10", "b8"), listOf("用", "同", "禺", "奧", "皿"), "「{b0}」或「{b3}」的外框。"),
        AuxShape(listOf("b11"), listOf("冠", "罕", "骨", "旁", "雷"), "「{b8}」變矮的形狀。"),
        AuxShape(listOf("b19", "b20"), listOf("冎", "渦", "骨", "體"), "「{b8}」內作累增式衍生，即內有重影。"),
        AuxShape(listOf("b12", "b14", "b23", "b13", "b15"), listOf("望", "亙", "炙", "然", "豹"), "斜「{b0}」形。"),
        AuxShape(listOf("b16", "b17"), listOf("愛", "采", "受", "溪", "菜"), "「{b15}」的整形。"),
    ),
    'C' to listOf(
        AuxShape(listOf("c0", "c1"), listOf("鑒", "淦", "銅", "劉", "鏡"), "「{c0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("c2"), listOf("丫", "弟", "业", "僕", "尞"), "「{c0}」下方的兩點。"),
        AuxShape(listOf("c3", "c4", "c5"), listOf("只", "谷", "亦", "扒", "巷"), "「{c2}」倒轉的形狀。"),
        AuxShape(listOf("c6", "c9"), listOf("四", "西", "空", "詹", "沿"), "「{c3}」的變形。"),
    ),
    'D' to listOf(
        AuxShape(listOf("d0", "d1", "d2", "d7"), listOf("來", "困", "相", "茶", "东"), "「{d0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("d3", "d4"), listOf("才", "子", "乎", "爭", "孩"), "「{d7}」的主榦。"),
        AuxShape(listOf("d5", "d6"), listOf("皮", "也", "五", "韋", "決"), "「{d3}」90度躺臥。"),
    ),
    'E' to listOf(
        AuxShape(listOf("e0", "e1"), listOf("冰", "永", "丞", "踏", "氹"), "「{e0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("e3", "e4", "e5"), listOf("支", "叉", "各", "厦", "及"), "「{e0}」的左右兩邊筆畫相疊。"),
        AuxShape(listOf("e2"), listOf("沿", "溪", "塗", "衍", "匯"), "「{e0}」偏旁的形狀。"),
        AuxShape(listOf("e7", "e6", "e8"), listOf("求", "錄", "康", "黎", "鰥"), "「{e0}」字底的形狀。"),
        AuxShape(listOf("e9"), listOf("犀", "遲", "屬", "矚", "皐"), "「{e8}」的變形。（五代新增）", fifthOnly = true),
    ),
    'F' to listOf(
        AuxShape(listOf("f0", "f1"), listOf("灰", "秋", "焚", "灶", "炎"), "「{f0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("f2"), listOf("照", "鯉", "鳥", "盡", "駒"), "「{f0}」字底的形狀。"),
        AuxShape(listOf("f3", "f5", "f7"), listOf("絲", "係", "平", "尚", "示"), "「{f2}」減一點。或輕微改變筆形。「{f5}」也是「{f0}」的上半部。"),
        AuxShape(listOf("f4", "f6"), listOf("桜", "覚", "戦", "佥", "米"), "「{f3}」或「{f5}」倒轉的形狀。「{f6}」也是「{f0}」的上半部。"),
        AuxShape(listOf("f8", "f9", "f11"), listOf("不", "祈", "否", "社"), "「{f5}」的衍生形。"),
    ),
    'G' to listOf(
        AuxShape(listOf("g0", "g1"), listOf("走", "再", "里", "球", "動"), "「{g0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("g2", "g3"), listOf("仕", "吉", "款", "樹", "壻"), "「{g0}」的變形。"),
    ),
    'H' to listOf(
        AuxShape(listOf("h0", "h1"), listOf("竺", "簡", "符", "噬"), "「{h0}」的原形。或「竹字頭」。"),
        AuxShape(listOf("h2", "h3", "h4", "h5"), listOf("乃", "亢", "牛", "白", "千"), "「斜」形，「{h0}」的首筆。"),
        AuxShape(listOf("h6"), listOf("后", "反", "爪", "析", "爬"), "「{h5}」的衍生形。"),
    ),
    'I' to listOf(
        AuxShape(listOf("i0"), listOf("戒", "戚", "越", "幾", "我"), "「{i0}」的原形。"),
        AuxShape(listOf("i1", "i4"), listOf("冰", "尤", "社", "之"), "「點」形，「{i0}」的最頂一筆。"),
        AuxShape(listOf("i2"), listOf("庫", "廁", "廈", "鷓", "渡"), "「{i4}」向下衍生。"),
        AuxShape(listOf("i3"), listOf("台", "去", "糸", "充", "芸"), "「{i1}」向左衍生。"),
    ),
    'J' to listOf(
        AuxShape(listOf("j0", "j1", "j3"), listOf("古", "車", "哉", "辦", "刊"), "「{j0}」的原形，橫豎相「交」之形。包括書法上爲美化而輕微左撇者。"),
        AuxShape(listOf("j2"), listOf("安", "宋", "空", "佇", "萱"), "「{j0}」的左右兩端向下垂，中間向上縮。"),
    ),
    'K' to listOf(
        AuxShape(listOf("k0", "k1", "k11"), listOf("爽", "淹", "器", "決", "奇"), "「{k0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("k2"), listOf("右", "力", "九", "老", "希"), "「{k0}」的左上角。"),
        AuxShape(listOf("k4", "k5"), listOf("文", "丈", "希", "敎", "狗"), "撇捺交「叉」之形，「{k2}」改變角度。"),
        AuxShape(listOf("k3"), listOf("病", "痛", "痊", "痴", "嫉"), "「{k2}」的變形衍生。"),
    ),
    'L' to listOf(
        AuxShape(listOf("l0"), listOf("忠", "仲", "史", "事", "虫"), "「{l0}」的原形。"),
        AuxShape(listOf("l1", "l2"), listOf("引", "川", "介", "亦", "冘"), "「縱」形，「{l0}」的中間。包括書法上爲美化而輕微左撇者。"),
        AuxShape(listOf("l3", "l4", "l5"), listOf("書", "盡", "事", "唐", "庚"), "「{l0}」的變形，上下皆豎。或輕微改變筆形。"),
        AuxShape(listOf("l6"), listOf("衫", "褲", "被", "裇", "襪"), "「{l3}」的變形，上下皆豎。"),
    ),
    'M' to listOf(
        AuxShape(listOf("m0"), listOf("旦", "低", "天", "不", "合"), "「{m0}」的原形，「橫」形。"),
        AuxShape(listOf("m1", "m6"), listOf("刁", "冰", "匀", "羽", "劃"), "「{m0}」的整形。"),
        AuxShape(listOf("m2"), listOf("原", "歷", "危", "釐"), "「{m0}」左端向下衍生。"),
        AuxShape(listOf("m3"), listOf("石", "百", "豚", "光", "狀"), "「{m2}」的變形。"),
        AuxShape(listOf("m4", "m5"), listOf("空", "巫", "丘", "哥", "功"), "「{m0}」累增式向下衍生，有如下方連着了重影。"),
    ),
    'N' to listOf(
        AuxShape(listOf("n0"), listOf("弦", "窮", "疆", "弟", "夷"), "「{n0}」的原形。"),
        AuxShape(listOf("n1"), listOf("丁", "了", "予", "到", "赤"), "豎「鉤」形，「{n0}」的末尾。"),
        AuxShape(listOf("n2", "n3", "n12", "n11"), listOf("乃", "承", "今", "丑", "吳"), "橫「鉤」形，「{n1}」90度躺臥，「{n0}」的首筆。或輕微改變筆形。"),
        AuxShape(listOf("n4", "n5"), listOf("你", "色", "陷", "久", "夕"), "「{n2}」向左衍生。"),
        AuxShape(listOf("n7", "n8", "n9", "n10"), listOf("乞", "亢", "役", "飛", "佩"), "「{n2}」向下衍生。"),
    ),
    'O' to listOf(
        AuxShape(listOf("o0", "o2", "o3", "o4", "o5"), listOf("走", "以", "舍", "內", "陝"), "「{o0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("o6"), listOf("氣", "海", "知", "攻", "御"), "「{o0}」的末筆變形。"),
        AuxShape(listOf("o7", "o8"), listOf("仁", "確", "眾", "丘", "岳"), "「{o0}」偏旁的形狀。或首筆略爲整形。"),
        AuxShape(listOf("o9", "o10"), listOf("啄", "象", "飞", "飛", "兆"), "「{o0}」的右邊。或輕微改變筆形。"),
        AuxShape(listOf("o11", "o12", "o13", "o14"), listOf("尺", "夫", "規", "迭", "之"), "「{o0}」的末筆。包括書法上讓右縮點者。"),
    ),
    'P' to listOf(
        AuxShape(listOf("p0"), listOf("思", "沁", "悶", "寧", "必"), "「{p0}」的原形。"),
        AuxShape(listOf("p1"), listOf("怕", "怡", "恆", "慳", "筷"), "「{p0}」偏旁的形狀。"),
        AuxShape(listOf("p2", "p3"), listOf("恭", "慕", "忝", "添", "隳"), "「{p0}」字底的形狀。"),
        AuxShape(listOf("p4", "p5", "p6", "p7", "p8", "p9"), listOf("旨", "老", "化", "屯", "頃"), "取「{p0}」的中央形。或輕微改變筆形。"),
        AuxShape(listOf("p10", "p11", "p12"), listOf("託", "虐", "也", "世", "切"), "「{p7}」的變形。"),
        AuxShape(listOf("p13", "p14"), listOf("代", "民", "低", "式", "曳"), "「{p10}」的變形。"),
        AuxShape(listOf("p15", "p17", "p16"), listOf("砲", "渴", "鸟", "象"), "「{p0}」中央的倒轉。"),
    ),
    'Q' to listOf(
        AuxShape(listOf("q0"), listOf("拿", "掰", "擧", "挙", "罉"), "「{q0}」的原形。"),
        AuxShape(listOf("q1"), listOf("打", "浙", "誓", "找", "我"), "「{q0}」偏旁的形狀。"),
        AuxShape(listOf("q2", "q3", "q4", "q9"), listOf("淸", "承", "羊", "耘", "扥"), "「{q0}」的主榦。"),
        AuxShape(listOf("q5", "q6"), listOf("夫", "那", "专", "看"), "「{q3}」的變形。或輕微改變筆形。"),
        AuxShape(listOf("q7", "q8"), listOf("降", "韋", "桀", "年", "鵇"), "「{q3}」的變形。或輕微改變筆形。"),
    ),
    'R' to listOf(
        AuxShape(listOf("r0"), listOf("吹", "石", "區", "巳", "官"), "「{r0}」的原形。內部不含其他筆畫。"),
    ),
    'S' to listOf(
        AuxShape(listOf("s0", "s1"), listOf("尺", "局", "旎", "戶", "房"), "「{s0}」的原形。"),
        AuxShape(listOf("s2"), listOf("己", "巨", "彗", "尹", "刍"), "「側」形，「{s1}」的上半部。"),
        AuxShape(listOf("s3", "s4", "s5"), listOf("司", "局", "成", "豕"), "「{s2}」的末尾縮短。或輕微改變筆形。"),
        AuxShape(listOf("s6", "s7", "s8"), listOf("臣", "虐", "姬", "區", "巨"), "「側」形，「{s2}」的反轉。"),
        AuxShape(listOf("s9", "s10"), listOf("耳", "耶", "長", "套", "髮"), "「{s6}」的半累增式衍生形，有如在形塊當中疊着半個重影。"),
        AuxShape(listOf("s11"), listOf("乍", "非", "假", "面"), "「{s6}」的豎筆上下延伸。（五代新增）", fifthOnly = true),
    ),
    'T' to listOf(
        AuxShape(listOf("t0"), listOf("甘", "庶", "燕", "革", "難"), "「{t0}」的原形。"),
        AuxShape(listOf("t1", "t2"), listOf("昔", "共", "其", "典", "畢"), "「{t0}」的末筆伸長。或輕微改變筆形。"),
        AuxShape(listOf("t3", "t4", "t5", "t6", "t7", "t8", "t9"), listOf("曲", "草", "雚", "卅", "卉"), "「並」形，兩側對稱，「{t0}」的主榦。"),
        AuxShape(listOf("t10", "t11"), listOf("虛", "聯", "關"), "「{t6}」的變形。"),
        AuxShape(listOf("t12", "t15"), listOf("业", "虚", "並", "皿", "卹"), "「{t1}」的主榦。"),
        AuxShape(listOf("t13", "t16"), listOf("豆", "益", "立", "并", "站"), "「{t12}」的變形。"),
    ),
    'U' to listOf(
        AuxShape(listOf("u0"), listOf("仙", "茁", "崑", "幽", "峽"), "「{u0}」的原形。"),
        AuxShape(listOf("u1"), listOf("齒", "凶", "目", "息", "画"), "「仰」形，「{u0}」的主要部份。"),
        AuxShape(listOf("u2", "u5"), listOf("孔", "光", "己", "輝", "改"), "「{u1}」的末尾縮短。包括書法上讓右屈鉤者。"),
        AuxShape(listOf("u3", "u4"), listOf("嗤", "艸", "逆", "朔", "芻"), "「{u0}」的豎筆伸長。"),
    ),
    'V' to listOf(
        AuxShape(listOf("v0", "v1"), listOf("汝", "娶", "好", "魏", "威"), "「{v0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("v2", "v3", "v4"), listOf("巡", "兪", "糸", "互", "彔"), "「紐」形，「{v0}」的主榦。或輕微改變筆形。"),
        AuxShape(listOf("v5", "v6"), listOf("県", "吳", "亡", "曷", "甚"), "「{v2}」改變角度。"),
        AuxShape(listOf("v7", "v8"), listOf("收", "以", "氏", "民", "瓜"), "「{v4}」改變角度。"),
        AuxShape(listOf("v9"), listOf("鼠", "鼬", "巤", "獵", "邋"), "把「{v7}」打斜。"),
        AuxShape(listOf("v10"), listOf("很", "展", "衣", "衷", "表"), "「{v7}」向右衍生。"),
    ),
    'W' to listOf(
        AuxShape(listOf("w0"), listOf("畦", "車", "畢", "宙", "伸"), "「{w0}」的原形。"),
        AuxShape(listOf("w1", "w2"), listOf("國", "罪", "黑", "衰", "貫"), "「方」形，「{w0}」的外框。內部含有其他筆畫。"),
        AuxShape(listOf("w3"), listOf("母", "毋", "海", "莓"), "「{w1}」的變形。"),
    ),
    'Y' to listOf(
        AuxShape(listOf("y0", "y1"), listOf("下", "外", "上", "卡", "正"), "「{y0}」的原形。或輕微改變筆形。"),
        AuxShape(listOf("y2", "y3", "y4", "y5"), listOf("充", "文", "亡", "母", "言"), "「{y0}」或「{y1}」90度躺臥。或輕微改變筆形。"),
        AuxShape(listOf("y6"), listOf("斗", "於", "冬", "尽"), "把「{y3}」的橫縮成點。"),
        AuxShape(listOf("y7", "y8", "y11"), listOf("連", "追", "逆", "巡", "漣"), "「{y6}」向下衍生。"),
    ),
)

private val THIRD_SHAPES = AUX_SHAPES.mapValues { (_, shapes) -> shapes.filterNot { it.fifthOnly } }

/** The two additional 水 / 尸 variants are specific to the fifth generation. */
fun auxiliaryShapes(generation: Int): Map<Char, List<AuxShape>> =
    if (generation == 3) THIRD_SHAPES else AUX_SHAPES
