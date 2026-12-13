package com.cangjie.practice.data

import com.cangjie.practice.platform.FileSettingsStore
import com.cangjie.practice.platform.atomicWrite
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * 桌面版設定檔：寫檔排咗喺背景（拉桿拉一下唔會寫幾十次檔），要確保最後真係有寫落去。
 */
class SettingsStoreTest {

    private lateinit var dir: File
    private lateinit var file: File

    @BeforeTest
    fun setUp() {
        dir = File.createTempFile("settings", "").let { it.delete(); it.mkdirs(); it }
        file = File(dir, "settings.properties")
    }

    @AfterTest
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun `改完設定之後寫得落檔，重開讀得返`() {
        val store = FileSettingsStore(file)
        store.putInt("sessionSize", 40)
        store.putBoolean("haptics", false)
        store.putString("scope", "RARE")
        store.flush()
        val reopened = FileSettingsStore(file)
        assertEquals(40, reopened.getInt("sessionSize", 20))
        assertFalse(reopened.getBoolean("haptics", true))
        assertEquals("RARE", reopened.getString("scope", ""))
    }

    @Test
    fun `背景寫檔會自己行，唔使人手 flush`() {
        val store = FileSettingsStore(file)
        store.putInt("keyboardScale", 115)
        // 背景線延遲幾百毫秒先寫；等夠長時間，唔好靠啱啱好嘅時間點
        val deadline = System.currentTimeMillis() + 5_000
        while (!file.exists() && System.currentTimeMillis() < deadline) Thread.sleep(50)
        assertTrue(file.exists(), "等咗五秒都未寫檔")
        assertEquals(115, FileSettingsStore(file).getInt("keyboardScale", 100))
    }

    @Test
    fun `還原備份即刻寫落檔，冇型別標記嘅舊值照收`() {
        val store = FileSettingsStore(file)
        store.putInt("stale", 1)
        store.restore(mapOf("gen" to "i:3", "scope" to "s:RARE", "empty" to "s:", "raw" to "abc"))
        // 唔 flush：還原係同步寫嘅
        val reopened = FileSettingsStore(file)
        assertEquals(3, reopened.getInt("gen", 5))
        assertEquals("RARE", reopened.getString("scope", ""))
        assertEquals("", reopened.getString("empty", "x"))
        assertEquals("abc", reopened.getString("raw", ""))
        assertFalse(reopened.contains("stale"), "還原應該清走備份入面冇嘅 key")
    }

    @Test
    fun `寫檔失敗之後再改設定，照樣會再排背景寫檔`() {
        val store = FileSettingsStore(file)
        // 個設定檔位置俾一個非空資料夾霸住：改名蓋唔落去，背景寫檔一定失敗
        val blocker = File(file, "block").apply { parentFile.mkdirs(); writeText("x") }
        store.putInt("sessionSize", 40)
        Thread.sleep(1_000)
        blocker.delete()
        file.delete()
        // 以前：失敗留低「髒」標記，之後再改設定就唔會再排寫檔，一路要等到收工先寫
        store.putInt("sessionSize", 50)
        val deadline = System.currentTimeMillis() + 5_000
        while (!file.isFile && System.currentTimeMillis() < deadline) Thread.sleep(50)
        assertEquals(50, FileSettingsStore(file).getInt("sessionSize", 0))
    }

    @Test
    fun `資料夾已經刪咗就唔好幫佢起返`() {
        val store = FileSettingsStore(file)
        store.putInt("x", 1)
        dir.deleteRecursively()
        store.flush()
        assertFalse(dir.exists())
    }

    @Test
    fun `restore persistence failure is reported and old in-memory values survive`() {
        val store = FileSettingsStore(file)
        store.putInt("gen", 3)
        store.flush()
        assertTrue(file.delete())
        val blocker = File(file, "block").apply { parentFile.mkdirs(); writeText("x") }
        assertFailsWith<java.io.IOException> { store.restore(mapOf("gen" to "i:5")) }
        assertEquals(3, store.getInt("gen", 0))
        assertTrue(blocker.exists())
        assertTrue(dir.listFiles().orEmpty().none { it.name.startsWith(".cangjie-") })
    }

    @Test
    fun `interrupted atomic write preserves destination and cleans temporary file`() {
        file.writeText("original")
        val predictable = File(dir, file.name + ".tmp").apply { writeText("do not touch") }
        assertFailsWith<java.io.IOException> {
            atomicWrite(file) {
                it.write("partial".toByteArray())
                throw java.io.IOException("simulated interruption")
            }
        }
        assertEquals("original", file.readText())
        atomicWrite(file) { it.write("replacement".toByteArray()) }
        assertEquals("replacement", file.readText())
        assertEquals("do not touch", predictable.readText())
        assertTrue(dir.listFiles().orEmpty().none { it.name.startsWith(".cangjie-") })
    }

    @Test
    fun `concurrent snapshots cannot observe a half-restored settings map`() {
        val store = FileSettingsStore(file)
        val values = (1..100).associate { "key$it" to "i:$it" }
        store.restore(values)
        val executor = java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            val writer = executor.submit { repeat(20) { store.restore(values) } }
            val reader = executor.submit {
                repeat(1000) { assertEquals(values, store.snapshot()) }
            }
            writer.get(10, java.util.concurrent.TimeUnit.SECONDS)
            reader.get(10, java.util.concurrent.TimeUnit.SECONDS)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `malformed settings start with defaults and preserve the exact original`() {
        val original = "gen=3\nbroken=\\uZZZZ\n".toByteArray()
        file.writeBytes(original)
        val store = FileSettingsStore(file)
        assertNotNull(store.startupFailure)
        // A partially parsed value must not leak into this session.
        assertEquals(5, store.getInt("gen", 5))
        val preserved = dir.listFiles().orEmpty().single { it.name.startsWith("settings-recovery-") }
        assertTrue(original.contentEquals(preserved.readBytes()))
        store.putInt("gen", 5)
        store.flushPending()
        assertEquals(5, FileSettingsStore(file).getInt("gen", 0))
        assertTrue(original.contentEquals(preserved.readBytes()))
    }

    @Test
    fun `an unreadable original cannot be overwritten when preservation fails`() {
        assertTrue(file.mkdir())
        val original = File(file, "keep").apply { writeText("original") }
        val store = FileSettingsStore(file)
        assertNotNull(store.startupFailure)
        store.putInt("gen", 5)
        assertFailsWith<java.io.IOException> { store.flushPending() }
        assertEquals("original", original.readText())
        assertTrue(file.isDirectory)
    }
}
