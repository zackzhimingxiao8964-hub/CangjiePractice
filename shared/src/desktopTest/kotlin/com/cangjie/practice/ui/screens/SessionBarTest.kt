package com.cangjie.practice.ui.screens

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SessionBarTest {
    @Test
    fun compactPhonesKeepTheTitleAboveTheScore() {
        assertTrue(stackSessionProgress(320f, 1.4f, 2))
        assertTrue(stackSessionProgress(384f, 1f, 2))
        assertTrue(stackSessionProgress(420f, 1.4f, 1))
        assertTrue(stackSessionProgress(384f, 1.4f, 0))
    }

    @Test
    fun actionButtonsReserveTheirOwnWidth() {
        assertFalse(stackSessionProgress(384f, 1f, 0))
        assertFalse(stackSessionProgress(384f, 1f, 1))
        assertTrue(stackSessionProgress(384f, 1f, 2))
        assertFalse(stackSessionProgress(416f, 1f, 2))
        assertFalse(stackSessionProgress(824f, 2f, 2))
    }
}
