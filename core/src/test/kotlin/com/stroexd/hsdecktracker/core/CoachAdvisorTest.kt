package com.stroexd.hsdecktracker.core

import com.stroexd.hsdecktracker.core.cards.Card
import com.stroexd.hsdecktracker.core.cards.CardDatabase
import com.stroexd.hsdecktracker.core.tracker.CoachAdvisor
import com.stroexd.hsdecktracker.core.vision.CoachBoardReading
import com.stroexd.hsdecktracker.core.vision.CoachSnapshot
import com.stroexd.hsdecktracker.core.vision.ManaReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoachAdvisorTest {
    private val db = CardDatabase(listOf(
        Card(1, "TEST_MINION_1", "Two-cost minion", cost = 2, attack = 2, health = 2, type = "MINION", set = "TEST", collectible = true),
        Card(2, "TEST_SPELL_1", "Four-cost spell", cost = 4, type = "SPELL", set = "TEST", collectible = true),
        Card(3, "TEST_MINION_2", "Three-cost minion", cost = 3, attack = 3, health = 3, type = "MINION", set = "TEST", collectible = true),
        Card(4, "TEST_MINION_3", "Five-cost minion", cost = 5, attack = 5, health = 5, type = "MINION", set = "TEST", collectible = true),
    ))
    private fun snapshot(ownTurn: Boolean? = true, mana: Int? = 3, capturedAt: Long = 10_000L) =
        CoachSnapshot(
            capturedAt = capturedAt,
            ownTurn = ownTurn,
            board = mana?.let { CoachBoardReading(capturedAt, ManaReading(it, it), null, null, null) },
            estimatedHand = listOf(listOf(1), listOf(2), listOf(3), listOf(4)),
        )

    @Test fun openingKeepUsesOnlyUnambiguousEarlyPlays() {
        assertEquals(1, CoachAdvisor.openingKeep(listOf(listOf(3), listOf(2), listOf(1)), db)?.dbfId)
        assertEquals(null, CoachAdvisor.openingKeep(listOf(listOf(1, 4), listOf(2), listOf(4)), db))
    }

    @Test fun onlyShowsIdentifiedAffordableCardsOnOwnTurn() {
        val options = CoachAdvisor.playableCards(snapshot(), db, 10_100L)
        assertEquals(listOf("Three-cost minion", "Two-cost minion"), options.map { it.name })
        assertTrue(options.all { it.cost <= 3 })
    }

    @Test fun unknownStaleOrOpponentTurnProducesNoOptions() {
        assertTrue(CoachAdvisor.playableCards(snapshot(ownTurn = false), db, 10_100L).isEmpty())
        assertTrue(CoachAdvisor.playableCards(snapshot(mana = null), db, 10_100L).isEmpty())
        assertTrue(CoachAdvisor.playableCards(snapshot(capturedAt = 1_000L), db, 10_100L).isEmpty())
    }

    @Test fun ambiguousCardPrintingIsNotRecommended() {
        val ambiguous = snapshot().copy(estimatedHand = listOf(listOf(1, 4)))
        assertTrue(CoachAdvisor.playableCards(ambiguous, db, 10_100L).isEmpty())
    }
}
