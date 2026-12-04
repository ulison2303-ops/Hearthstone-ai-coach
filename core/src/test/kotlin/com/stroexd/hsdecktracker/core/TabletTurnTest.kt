package com.stroexd.hsdecktracker.core

import com.stroexd.hsdecktracker.core.tracker.GameEvent
import com.stroexd.hsdecktracker.core.vision.*
import kotlin.test.*

class TabletTurnTest {
    private val own = OcrLine("ЗАКОНЧИТЬ", .815f, .445f, .901f, .467f)
    private val enemy = own.copy(text = "ЧУЖОЙ ХОД")
    private val enemyCard = OcrLine("Тестовое существо", .20f, .48f, .32f, .51f)
    private fun tracker() = VisionGameTracker(CardNameIndex(listOf(10 to "Тестовое существо")))

    @Test
    fun tabletPanelNoLongerMasksTurnsAndOpponentPlays() {
        val tracker = tracker()
        val box = OverlayLayout.deckPanel(1996, 1248, OverlaySide.RIGHT, 230, 290, 375, 8)
        fun feed(time: Long, vararg lines: OcrLine) = tracker.onFrame(OcrFrame(time,
            lines.filterNot { line ->
                box.intersects(ScreenBox((line.left * 1996).toInt(), (line.top * 1248).toInt(),
                    (line.right * 1996).toInt(), (line.bottom * 1248).toInt()))
            }, aspect = 1.6f))
        repeat(8) { feed(it * 500L, own) }
        assertEquals(true, tracker.observedOwnTurn())
        feed(5_000, enemy)
        val events = feed(5_500, enemy, enemyCard)
        assertEquals(false, tracker.observedOwnTurn())
        assertTrue(events.any { it is GameEvent.TurnChanged })
        assertTrue(events.any { it is GameEvent.OpponentCardSeen })
    }

    @Test
    fun lostButtonDoesNotLeaveAStaleTurnLookingConfirmed() {
        val tracker = tracker()
        fun feed(time: Long, vararg lines: OcrLine) = tracker.onFrame(OcrFrame(time, lines.toList(), aspect = 1.6f))
        repeat(8) { feed(it * 500L, enemy) }
        assertEquals(false, tracker.observedOwnTurn())
        val lost = feed(20_000, enemyCard)
        assertTrue(tracker.turnRecognitionLost)
        assertNull(tracker.observedOwnTurn())
        assertFalse(lost.any { it is GameEvent.OpponentCardSeen })
        feed(21_000, own)
        feed(21_500, own)
        assertFalse(tracker.turnRecognitionLost)
        assertEquals(true, tracker.observedOwnTurn())
    }
}
