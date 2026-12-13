package com.cangjie.practice.ui

import com.cangjie.practice.data.UnicodeBlocks
import com.cangjie.practice.platform.openBundledAsset
import com.cangjie.practice.platform.verifiedFontFile
import java.awt.Font
import java.io.IOException
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class HanRenderingTest {
    @Test
    fun routedFontCanDisplayEveryAssignedCodePoint() {
        val fonts = HanFace.entries.associateWith { face ->
            openBundledAsset("fonts/${face.file}").use { Font.createFont(Font.TRUETYPE_FONT, it) }
        }
        val counts = mutableMapOf<HanFace, Int>()
        for (block in UnicodeBlocks.HAN) for (cp in block.first..block.last) {
            if (!UnicodeBlocks.isHan(cp)) continue
            val face = HanFace.forCodePoint(cp)
            assertTrue(fonts.getValue(face).canDisplay(cp), "${face.file} U+${cp.toString(16)}")
            counts[face] = counts.getOrDefault(face, 0) + 1
        }
        assertEquals(mapOf(HanFace.HANT to 27924, HanFace.P1 to 61646, HanFace.P2 to 13429), counts)
    }

    @Test
    fun supplementaryVariationSelectorsStayWithTheirBaseCharacter() {
        val selector = String(Character.toChars(0xE0100))
        val value = "倉頡𠀀${selector}𠮷𰀀\uFE00骨"
        val runs = mutableListOf<Pair<HanFace, String>>()
        forEachFontRun(value) { face, start, end -> runs.add(face to value.substring(start, end)) }
        assertEquals(listOf(
            HanFace.HANT to "倉頡", HanFace.P1 to "𠀀${selector}𠮷", HanFace.P2 to "𰀀\uFE00", HanFace.HANT to "骨"
        ), runs)
    }

    @Test
    fun changedFontCacheIsRepairedAndAnInvalidAssetCannotReplaceIt() {
        val dir = Files.createTempDirectory("cangjie-font-test-").toFile()
        try {
            val raw = "sample-font".toByteArray()
            val expected = MessageDigest.getInstance("SHA-256").digest(raw).joinToString("") { "%02x".format(it) }
            fun obtain() = verifiedFontFile(dir, "sample.ttf", expected) { raw.inputStream() }
            val file = obtain()
            assertTrue(file.readBytes().contentEquals(raw))
            file.writeText("sample-xxxx")
            assertTrue(obtain().readBytes().contentEquals(raw))
            assertEquals(file, verifiedFontFile(dir, "sample.ttf", expected) { error("should use cache") })
            assertFailsWith<IOException> {
                verifiedFontFile(dir, "other.ttf", expected) { byteArrayOf(0).inputStream() }
            }
            assertEquals(listOf(file), dir.listFiles()!!.toList())
        } finally {
            dir.deleteRecursively()
        }
    }
}
