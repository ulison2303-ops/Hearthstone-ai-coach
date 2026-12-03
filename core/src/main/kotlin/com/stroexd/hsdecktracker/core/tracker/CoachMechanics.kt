package com.stroexd.hsdecktracker.core.tracker

import com.stroexd.hsdecktracker.core.cards.Card
import com.stroexd.hsdecktracker.core.cards.CardDatabase

object CoachMechanics {
    /** null means the active-secret area could not be reliably read. Never show guesses as active secrets. */
    fun activeSecretCandidates(activeCount: Int?, state: TrackerState, db: CardDatabase, allowed: (Card) -> Boolean): List<Card> =
        if (activeCount == null || activeCount <= 0) emptyList() else secretCandidates(state, db, allowed)

    fun secretCandidates(state: TrackerState, db: CardDatabase, allowed: (Card) -> Boolean): List<Card> {
        if (!state.opponentClass.isPlayable) return emptyList()
        return db.deckCards.filter { it.isAllowedIn(state.opponentClass) && "SECRET" in it.mechanics && allowed(it) }
            .distinctBy { it.name }.sortedBy { it.name }
    }

    data class Progress(val label: String, val observed: Int, val target: Int)

    /** Only positive observations are displayed. These are observed plays, not resolved effects. */
    fun opponentProgress(state: TrackerState, db: CardDatabase): List<Progress> {
        val count = observedOpponentCthunPieces(state, db)
        return if (count > 0) listOf(Progress("К'Тун: замеченные части", count, 4)) else emptyList()
    }

    fun observedOpponentMechanics(state: TrackerState, db: CardDatabase): Map<String, Int> {
        val cards = state.opponentCards.mapNotNull(db::byDbfId)
        return listOf("BATTLECRY", "DEATHRATTLE", "SECRET").associateWith { key ->
            cards.count { key in it.mechanics }
        }.filterValues { it > 0 }
    }

    // Darkmoon C'Thun pieces have distinct IDs. Seen plays are not proof of resolution.
    private val pieces = setOf("DMF_254t1", "DMF_254t2", "DMF_254t3", "DMF_254t4")
    fun observedOpponentCthunPieces(state: TrackerState, db: CardDatabase): Int =
        state.opponentCards.mapNotNull { db.byDbfId(it)?.id }.filter { it in pieces }.distinct().size
}
