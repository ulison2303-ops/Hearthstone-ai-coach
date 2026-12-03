package com.stroexd.hsdecktracker.core

import com.stroexd.hsdecktracker.core.tracker.TrainingDamage
import com.stroexd.hsdecktracker.core.tracker.TrainingDamage.Play
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TrainingDamageTest {
    @Test
    fun ordersComboAfterAnEnabler() {
        val result = checkNotNull(TrainingDamage.analyze(3, 10, 2, listOf(Play(2, 2, 6), Play(1, 0)), false))
        assertTrue(result.lethal)
        assertEquals(listOf(1, 0), result.order)
        assertEquals(3, result.manaSpent)
        assertEquals(10, result.damage)
    }

    @Test
    fun prefersCheapestLethalAndUsesEachCardOnce() {
        val lethal = checkNotNull(TrainingDamage.analyze(4, 5, 0, listOf(Play(4, 9), Play(2, 5)), false))
        assertEquals(listOf(1), lethal.order)
        val nonLethal = checkNotNull(TrainingDamage.analyze(4, 6, 0, listOf(Play(2, 5)), false))
        assertFalse(nonLethal.lethal)
        assertEquals(5, nonLethal.damage)
    }

    @Test
    fun handlesAlreadyActiveComboAndRejectsInvalidInputs() {
        val result = checkNotNull(TrainingDamage.analyze(0, 3, 0, listOf(Play(0, 1, 2)), true))
        assertTrue(result.lethal)
        assertNull(TrainingDamage.analyze(0, 0, 0, emptyList(), false))
    }
}
