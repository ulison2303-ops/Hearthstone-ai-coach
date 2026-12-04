package com.stroexd.hsdecktracker.core.tracker

import com.stroexd.hsdecktracker.core.cards.Card
import com.stroexd.hsdecktracker.core.cards.CardDatabase
import com.stroexd.hsdecktracker.core.vision.CoachSnapshot

/** A verified option, not a claim that it is the strategically best move. */
data class PlayableCardOption(
    val name: String,
    val cost: Int,
    val type: String,
    val dbfIds: List<Int>,
)

object CoachAdvisor {
    /** Conservative early-board fallback when no matchup-specific mulligan statistics are available. */
    fun openingKeep(choices: List<List<Int>>, db: CardDatabase): Card? =
        choices.mapNotNull { ids ->
            val variants = ids.distinct().map { db.byDbfId(it) }
            val card = variants.firstOrNull() ?: return@mapNotNull null
            card.takeIf { variants.all { v -> v?.name == card.name && v.cost == card.cost && v.type == card.type } &&
                card.cost in 1..3 && card.type in setOf("MINION", "WEAPON") }
        }.minByOrNull { it.cost }

    /**
     * Return cards that are certainly identified and affordable at the currently observed mana.
     * Ambiguous OCR variants, stale frames, unknown mana and opponent turns produce no advice.
     * Costs are printed/base costs; cost modifiers are not inferred.
     */
    fun playableCards(snapshot: CoachSnapshot?, db: CardDatabase, now: Long): List<PlayableCardOption> {
        if (snapshot == null || !snapshot.isFresh(now) || snapshot.ownTurn != true) return emptyList()
        val mana = snapshot.board?.ownMana?.available ?: return emptyList()
        if (mana !in 0..10 || snapshot.estimatedHand.isEmpty()) return emptyList()

        return snapshot.estimatedHand.mapNotNull { candidates ->
            val cards = candidates.distinct().mapNotNull(db::byDbfId)
            val identities = cards.distinctBy { listOf(it.name, it.cost.toString(), it.type) }
            val card = identities.singleOrNull() ?: return@mapNotNull null
            if (card.name.isBlank() || card.cost !in 0..mana || !card.isDeckCard) return@mapNotNull null
            PlayableCardOption(card.name, card.cost, card.type, cards.map(Card::dbfId).distinct())
        }.distinctBy { it.name to it.cost }
            .sortedWith(compareByDescending<PlayableCardOption> { it.cost }.thenBy { it.name })
    }
}
