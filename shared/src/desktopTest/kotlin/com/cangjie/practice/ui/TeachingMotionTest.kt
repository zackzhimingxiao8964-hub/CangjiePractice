package com.cangjie.practice.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Android「移除動畫」會將 [MotionDurationScale] 設做 0，`animateTo` 一開始就跳去終點 ——
 * 拆字動畫以前就係咁「消失」。呢度用一個假時鐘逐格行，證明包住 [TeachingMotion] 之後
 * 照樣係一格一格播，冇包嘅話就真係一下跳曬。
 */
class TeachingMotionTest {

    /** 每次要一格就行 16 毫秒，順手數下行咗幾多格。 */
    private class StepClock : MonotonicFrameClock {
        var nanos = 0L
        var frames = 0
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
            frames++
            nanos += 16_000_000L
            return onFrame(nanos)
        }
    }

    private object AnimationsOff : MotionDurationScale {
        override val scaleFactor: Float = 0f
    }

    @Test
    fun `系統閂咗動畫：唔包就一下跳去尾，包住就逐格播`() = runBlocking {
        val clock = StepClock()
        val a = Animatable(0f)
        withContext(clock + AnimationsOff) {
            a.animateTo(1000f, tween(1000, easing = LinearEasing))
        }
        assertEquals(1000f, a.value)
        assertTrue(clock.frames <= 2, "冇包嘅話應該即刻跳去尾，行咗 ${clock.frames} 格")

        a.snapTo(0f)
        clock.frames = 0
        withContext(clock + AnimationsOff) {
            withContext(TeachingMotion) { a.animateTo(1000f, tween(1000, easing = LinearEasing)) }
        }
        assertEquals(1000f, a.value)
        assertTrue(clock.frames >= 50, "包住之後一秒要行足大約 60 格，得 ${clock.frames} 格")
    }
}
