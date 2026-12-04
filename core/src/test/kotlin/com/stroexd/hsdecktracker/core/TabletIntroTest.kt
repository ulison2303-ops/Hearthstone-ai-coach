package com.stroexd.hsdecktracker.core

import com.stroexd.hsdecktracker.core.cards.HsClass
import com.stroexd.hsdecktracker.core.tracker.GameEvent
import com.stroexd.hsdecktracker.core.vision.CardNameIndex
import com.stroexd.hsdecktracker.core.vision.OcrFrame
import com.stroexd.hsdecktracker.core.vision.OcrLine
import com.stroexd.hsdecktracker.core.vision.VisionGameTracker
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TabletIntroTest {
    @Test
    fun recognizesVerticalTabletLabelsBeforeTheMulligan() {
        val tracker = VisionGameTracker(CardNameIndex(emptyList()))
        // Class text and coordinates from a 1728 x 1080 tablet recording. No player names.
        val events = tracker.onFrame(OcrFrame(1_000, listOf(
            OcrLine("ЖРЕЦ", 0.0032f, 0.0639f, 0.0366f, 0.0811f),
            OcrLine("ЖРЕЦ", 0.7228f, 0.4903f, 0.7733f, 0.5168f),
            OcrLine("РЫШАРЬ СМЕРТИ", 0.0636f, 0.8643f, 0.1505f, 0.8795f),
            OcrLine("РЫЦАРЬ СМЕРТИ", 0.2406f, 0.9725f, 0.3782f, 0.9938f),
        ), aspect = 1.6f))
        val partial = tracker.onFrame(OcrFrame(1_500, listOf(
            OcrLine("РЫЦАРЬ СМЕРТИ", 0.2406f, 0.9725f, 0.3782f, 0.9938f),
        ), aspect = 1.6f))
        assertTrue(partial.filterIsInstance<GameEvent.ClassDetected>().isEmpty(),
            "A missing label must not swap the players")
        assertEquals(VisionGameTracker.Phase.MULLIGAN, tracker.phase)
        assertTrue(GameEvent.GameStarted in events)
        assertEquals(listOf(GameEvent.ClassDetected(false, HsClass.PRIEST),
            GameEvent.ClassDetected(true, HsClass.DEATHKNIGHT)), events.filterIsInstance<GameEvent.ClassDetected>())
    }
}
