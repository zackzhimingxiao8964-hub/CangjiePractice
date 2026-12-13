package com.cangjie.practice

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.ArrayDeque

/**
 * A process-owned FIFO for short, transactional database writes. Cancelling a screen or a caller
 * waiting for [flush] does not cancel accepted work. A failed item stays at the head until retry.
 * This is an in-memory queue: forced process termination can still discard uncommitted work.
 */
internal class PendingWrites(dispatcher: CoroutineDispatcher = Dispatchers.IO) {
    internal data class Status(val completed: Long = 0, val failure: Throwable? = null)
    private data class Write(val sequence: Long, val action: () -> Unit)

    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val queue = ArrayDeque<Write>()
    private var enqueued = 0L
    private var worker: Job? = null
    private val state = MutableStateFlow(Status())
    val status = state.asStateFlow()

    fun enqueue(action: () -> Unit) = synchronized(lock) {
        queue.addLast(Write(++enqueued, action))
        if (state.value.failure == null) startLocked()
    }

    private fun startLocked() {
        if (worker != null || queue.isEmpty()) return
        val job = scope.launch(start = CoroutineStart.LAZY) { drain() }
        worker = job
        job.start()
    }

    private fun drain() {
        while (true) {
            val next = synchronized(lock) {
                queue.peekFirst() ?: run { worker = null; return }
            }
            try {
                next.action()
            } catch (failure: Exception) {
                synchronized(lock) {
                    state.value = state.value.copy(failure = failure)
                    worker = null
                }
                return
            }
            synchronized(lock) {
                queue.removeFirst()
                state.value = Status(completed = next.sequence)
            }
        }
    }

    /** Retry failures and wait for every item accepted before this call, without blocking Main. */
    suspend fun flush(): Throwable? {
        val target = synchronized(lock) {
            if (state.value.completed >= enqueued) return null
            state.value = state.value.copy(failure = null)
            startLocked()
            enqueued
        }
        val done = state.first { it.completed >= target || it.failure != null }
        return if (done.completed >= target) null else done.failure
    }
}
