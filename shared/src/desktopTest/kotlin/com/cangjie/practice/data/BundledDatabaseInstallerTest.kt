package com.cangjie.practice.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BundledDatabaseInstallerTest {
    private fun gzip(bytes: ByteArray): ByteArray = ByteArrayOutputStream().apply {
        GZIPOutputStream(this).use { it.write(bytes) }
    }.toByteArray()

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }

    private fun withDirectory(block: (File) -> Unit) {
        val directory = Files.createTempDirectory("cangjie-asset-test").toFile()
        try {
            block(directory)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun `truncated and same size corrupted installed databases are repaired`() = withDirectory { directory ->
        val original = ByteArray(1_100_000) { (it % 251).toByte() }
        val compressed = gzip(original)
        val file = File(directory, "cangjie-v8.db")
        val installer = BundledDatabaseInstaller(file, original.size.toLong(), sha256(original)) {
            ByteArrayInputStream(compressed)
        }
        // The previous >1 MB readiness heuristic incorrectly accepted this truncated file.
        file.writeBytes(original.copyOf(1_050_000))
        assertFalse(installer.isReady())
        installer.prepare()
        assertContentEquals(original, file.readBytes())
        val corrupted = original.copyOf().apply { this[lastIndex] = (this[lastIndex] + 1).toByte() }
        file.writeBytes(corrupted)
        assertFalse(installer.isReady())
        installer.prepare()
        assertTrue(installer.isReady())
        assertContentEquals(original, file.readBytes())
    }

    @Test
    fun `bad asset digest never replaces existing file and cleans temporary output`() = withDirectory { directory ->
        val expected = byteArrayOf(1, 2, 3, 4)
        val previous = byteArrayOf(7, 8)
        val file = File(directory, "dictionary.db").apply { writeBytes(previous) }
        val installer = BundledDatabaseInstaller(file, expected.size.toLong(), sha256(expected)) {
            ByteArrayInputStream(gzip(byteArrayOf(4, 3, 2, 1)))
        }
        assertFailsWith<IllegalStateException> { installer.prepare() }
        assertContentEquals(previous, file.readBytes())
        assertEquals(listOf("dictionary.db"), directory.list()!!.filterNot { it.endsWith(".install.lock") })
    }

    @Test
    fun `decompression is stopped at the declared asset bound and can be retried`() = withDirectory { directory ->
        val expected = ByteArray(1024) { 5 }
        val file = File(directory, "dictionary.db")
        var compressed = gzip(ByteArray(200_000) { 5 })
        val installer = BundledDatabaseInstaller(file, expected.size.toLong(), sha256(expected)) {
            ByteArrayInputStream(compressed)
        }
        var reported = 0L
        assertFailsWith<IllegalStateException> { installer.prepare { reported = it } }
        assertTrue(reported <= expected.size)
        assertFalse(file.exists())
        assertTrue(directory.list()!!.all { it.endsWith(".install.lock") })
        compressed = gzip(expected)
        installer.prepare()
        assertContentEquals(expected, file.readBytes())
        assertTrue(installer.isReady())
    }

    @Test
    fun `a verified installation does not reopen or decompress the bundled asset`() = withDirectory { directory ->
        val expected = byteArrayOf(1, 2, 3)
        val file = File(directory, "dictionary.db").apply { writeBytes(expected) }
        val installer = BundledDatabaseInstaller(file, expected.size.toLong(), sha256(expected)) {
            error("verified database must not be extracted again")
        }
        installer.prepare()
        assertContentEquals(expected, file.readBytes())
    }

    @Test
    fun `concurrent installers share one verified installation`() = withDirectory { directory ->
        val expected = ByteArray(1_100_000) { (it % 251).toByte() }
        val compressed = gzip(expected)
        val file = File(directory, "dictionary.db")
        val opened = AtomicInteger()
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)
        try {
            val tasks = List(2) {
                executor.submit {
                    start.await()
                    BundledDatabaseInstaller(file, expected.size.toLong(), sha256(expected)) {
                        opened.incrementAndGet()
                        ByteArrayInputStream(compressed)
                    }.prepare()
                }
            }
            start.countDown()
            tasks.forEach { it.get(10, TimeUnit.SECONDS) }
            assertEquals(1, opened.get())
            assertContentEquals(expected, file.readBytes())
        } finally {
            executor.shutdownNow()
        }
    }
}
