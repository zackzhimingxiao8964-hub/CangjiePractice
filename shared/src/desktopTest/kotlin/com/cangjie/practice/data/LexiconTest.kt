package com.cangjie.practice.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * 字義嘅緊湊格式同港台標準。格式由 `tools/lexicon.py` 寫、呢邊讀，兩邊一改錯就靜靜雞冇字義，
 * 所以用碼表入面真係會出現嘅樣本測。
 */
class LexiconTest {

    private val rs = "\u001E"
    private val us = "\u001F"
    private val gs = "\u001D"

    private fun info(cp: Int, zh: String = "", zhStd: String = "", yue: String = "", yueStd: String = "",
                     hk: Int = 0, tw: Int = 0, df: String = "", en: String = "") = CharInfo(
        cp = cp, cj3 = listOf("a"), cj5 = listOf("a"), strokes = 0, radical = 0,
        jyutping = "", pinyin = "", definition = df, tier = 1, block = "URO",
        meaningZh = zh, englishPacked = en, yuePacked = yue, hkForm = hk, twForm = tw,
        meaningZhStd = zhStd, yueStdPacked = yueStd
    )

    @Test
    fun `粵典條目：讀音、詞性、義項同例句`() {
        val packed = "haang4${us}動詞${us}用腳前進${gs}to walk${gs}我行返屋企。${gs}I walked home." +
            "${us}陸上交通工具運行${gs}to run${gs}${gs}" +
            "${rs}hong4${us}名詞${us}${gs}${gs}${gs}"      // 空義項唔要，成條冇義項亦唔要
        val e = YueEntry.unpack(packed)
        assertEquals(1, e.size)
        assertEquals("haang4", e[0].jyutping)
        assertEquals("動詞", e[0].pos)
        assertEquals(2, e[0].senses.size)
        assertEquals("I walked home.", e[0].senses[0].exampleEng)
        assertEquals("", e[0].senses[1].example)
    }

    @Test
    fun `教育部淨係寫異體字嗰陣，認得出正字`() {
        val zh = CharMeaning.unpack("${us}「線」的異體字。")
        assertEquals("線", zh.variantOf())
        assertNull(CharMeaning.unpack("ㄒㄧㄢˋ${us}[名]\n1.用棉、麻、絲…").variantOf())
        // 一個音係正式釋義、一個音係異體（例如「参」）就唔當異體字
        assertNull(CharMeaning.unpack("ㄙㄢ${us}三的大寫。${rs}${us}「參」的異體字。").variantOf())
    }

    @Test
    fun `異體字出題卡出正字嗰條，前面標明，原文一字不改`() {
        val 綫 = info(0x7DAB, zh = "${us}「線」的異體字。", zhStd = "ㄒㄧㄢˋ${us}[名]\n1.用棉、麻、絲", hk = 0x7DAB, tw = 0x7DDA)
        assertEquals("〔同「線」〕[名] 1.用棉、麻、絲", 綫.moePreview())
        assertNull(綫.otherForm(Region.HK), "綫本身就係香港標準寫法")
        assertEquals("線", 綫.otherForm(Region.TW))
    }

    @Test
    fun `字義標準揀香港就粵典行先，冇先用教育部；台灣相反`() {
        val c = info(0x884C, zh = "ㄒㄧㄥˊ${us}走", yue = "haang4${us}動詞${us}用腳前進${gs}to walk${gs}${gs}")
        assertEquals("用腳前進", c.chinesePreview(Region.HK))
        assertEquals("走", c.chinesePreview(Region.TW))
        val moeOnly = info(0x4E00, zh = "ㄧ${us}數目")
        assertEquals("數目", moeOnly.chinesePreview(Region.HK))
    }

    @Test
    fun `粵典冇收、香港寫法有收，就借香港寫法嗰條並且標明`() {
        val 衛 = info(0x885B, yueStd = "wai6${us}動詞${us}保護${gs}to guard${gs}${gs}", hk = 0x885E, tw = 0x885B)
        assertEquals("〔香港寫「衞」〕保護", 衛.yuePreview())
    }

    @Test
    fun `英文：Unihan 行先，冇就 CC-CEDICT，再冇就粵典`() {
        assertEquals("line", info(1, df = "line", en = "xiàn${us}thread").englishGloss)
        assertEquals("thread; string", info(1, en = "xiàn${us}thread; string${rs}xian${us}x").englishGloss)
        assertEquals("to walk", info(1, yue = "haang4${us}動詞${us}用腳前進${gs}to walk${gs}${gs}").englishGloss)
        assertTrue(info(1).englishGloss.isEmpty())
    }
}
