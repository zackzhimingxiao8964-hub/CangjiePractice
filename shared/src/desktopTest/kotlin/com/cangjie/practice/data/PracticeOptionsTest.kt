package com.cangjie.practice.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PracticeOptionsTest {
    private val db by lazy { CangjieDb.get() }
    private val grades = listOf(Scope.P12, Scope.P34, Scope.P56)

    @Test
    fun defaultsKeepTheThreeBandsSeparateInBothGenerations() {
        for (gen in listOf(3, 5)) for (region in Region.entries) {
            val options = PracticeOptions(region)
            val order = RegionalFrequency.ranked(region)
            val scopes = listOf(Scope.COMMON, Scope.COMMON2, Scope.LESS)
            assertEquals(order, scopes.flatMap { db.pool(it, gen, options).asList() })
            assertEquals(1000, db.countIn(Scope.COMMON, gen, options))
            assertFalse('抹'.code in db.pool(Scope.COMMON, gen, options))
            val browse = db.browsePool(gen, region)
            assertEquals(order, browse.take(3000))
            assertEquals(102999, browse.toSet().size)
            assertEquals(102999, browse.size)
            assertEquals(5459, db.countIn(Scope.BIG5_FIRST, gen, options))
        }
    }

    @Test
    fun gradeSelectionFiltersBeforeAddingOtherForms() {
        for (gen in listOf(3, 5)) for (region in Region.entries) {
            val options = PracticeOptions(region)
            val full = options.copy(frequentSchoolOnly = false)
            val ranks = RegionalFrequency.ranked(region)
            val primary = db.pool(Scope.PRIMARY, gen, full).toSet()
            val allGrades = grades.flatMap { db.pool(it, gen, full).asList() }
            assertEquals(if (region == Region.HK) 2627 else 2700, primary.size)
            assertEquals(primary, allGrades.toSet())
            assertEquals(primary.size, allGrades.size)
            assertEquals(ranks.take(1000).filter { it in primary }, db.pool(Scope.SCHOOL_DAILY, gen, options).toList())
            grades.forEachIndexed { i, grade ->
                val original = db.pool(grade, gen, full).toSet()
                val subset = db.pool(grade, gen, options)
                assertEquals(ranks.take((i + 1) * 1000).filter { it in original }, subset.toList())
                assertTrue(subset.size >= 60)
                assertEquals(subset.size, db.countIn(grade, gen, options))
                assertTrue(db.randomFrom(grade, gen, 60, options).all { it in subset })
            }
            if (region == Region.HK) {
                assertFalse('抹'.code in db.pool(Scope.P12, gen, options))
                assertTrue('抹'.code in db.pool(Scope.P12, gen, full))
            }
        }
    }

    @Test
    fun switchesExpandExercisesWithoutChangingTheDictionary() {
        for (gen in listOf(3, 5)) for (region in Region.entries) {
            val options = PracticeOptions(region)
            val common = db.pool(Scope.COMMON, gen, options).toSet()
            val all = options.copy(includeVariants = true, includeSimplified = true, includeHistorical = true)
            val expanded = db.pool(Scope.COMMON, gen, all)
            assertEquals(expanded.size, expanded.toSet().size)
            assertTrue(expanded.toSet().containsAll(common))
            assertTrue("书学".all { it.code !in common && it.code in expanded })
            assertTrue("线".all { it.code in db.pool(Scope.PRIMARY, gen, all) })
            assertEquals(RegionalForms.historical, db.pool(Scope.HISTORICAL, gen, options).toSet())
            assertEquals(102999, db.countIn(Scope.ALL, gen, all))
            assertEquals(102999, db.countIn(Scope.ALL, gen, options))
        }
    }
}
