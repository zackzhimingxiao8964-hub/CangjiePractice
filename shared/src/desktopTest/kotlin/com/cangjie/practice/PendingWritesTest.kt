package com.cangjie.practice

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PendingWritesTest {
    @Test
    fun `failed write and following records remain ordered until retry`() = runBlocking {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            val writes = PendingWrites(dispatcher)
            val available = AtomicBoolean(false)
            val saved = Collections.synchronizedList(mutableListOf<Int>())
            writes.enqueue {
                if (!available.get()) throw IOException("disk full")
                saved.add(1)
            }
            writes.enqueue { saved.add(2) }
            assertIs<IOException>(withTimeout(5_000) { writes.flush() })
            assertTrue(saved.isEmpty(), "Later records must not overtake a failed record")
            available.set(true)
            assertNull(withTimeout(5_000) { writes.flush() })
            assertEquals(listOf(1, 2), saved)
            assertNull(writes.flush())
        }
    }

    @Test
    fun `cancelling screen waiting for flush does not cancel accepted records`() = runBlocking {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            val writes = PendingWrites(dispatcher)
            val started = CountDownLatch(1)
            val release = CountDownLatch(1)
            val saved = AtomicBoolean(false)
            writes.enqueue {
                started.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                saved.set(true)
            }
            val screen = launch(start = CoroutineStart.UNDISPATCHED) { writes.flush() }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            screen.cancelAndJoin()
            release.countDown()
            assertNull(withTimeout(5_000) { writes.flush() })
            assertTrue(saved.get())
        }
    }

    @Test
    fun `records arriving while another write runs are saved once in order`() = runBlocking {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { dispatcher ->
            val writes = PendingWrites(dispatcher)
            val started = CountDownLatch(1)
            val release = CountDownLatch(1)
            val saved = Collections.synchronizedList(mutableListOf<Int>())
            writes.enqueue {
                started.countDown()
                check(release.await(5, TimeUnit.SECONDS))
                saved.add(0)
            }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            (1..100).forEach { number -> writes.enqueue { saved.add(number) } }
            release.countDown()
            assertNull(withTimeout(5_000) { writes.flush() })
            assertEquals((0..100).toList(), saved)
        }
    }
}
