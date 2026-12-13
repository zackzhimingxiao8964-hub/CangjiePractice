package com.cangjie.practice.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SurvivalGameTest {
    @Test
    fun `a batch load pauses the timer across questions and levels`() {
        val game = SurvivalGame()
        game.start(3)
        assertEquals(3, game.generation)
        assertTrue(game.loadingQuestions)
        assertEquals(0, game.loadedLevel)
        assertFalse(game.tick(10_000))

        game.questionsLoaded()
        assertFalse(game.loadingQuestions)
        assertEquals(1, game.loadedLevel)
        assertFalse(game.tick(1_000))
        assertEquals(8_000L, game.timeLeftMs)

        repeat(SurvivalGame.LEVEL_STEP) { game.onCorrect() }
        assertEquals(2, game.level)
        game.requestQuestions()
        assertTrue(game.loadingQuestions)
        assertFalse(game.tick(10_000))
        assertEquals(8_000L, game.timeLeftMs)

        game.questionsLoaded()
        assertEquals(2, game.loadedLevel)
        assertEquals(8_500L, game.timeLeftMs)
        assertTrue(game.tick(8_500))
    }
}
