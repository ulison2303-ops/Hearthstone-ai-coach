package com.stroexd.hsdecktracker.core

import com.stroexd.hsdecktracker.core.vision.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CoachBoardReaderTest {
    private fun line(s: String, x: Float, y: Float) = OcrLine(s, x-.005f,y-.005f,x+.005f,y+.005f)
    @Test fun readsBoard() {
        val b = CoachBoardReader.read(OcrFrame(1L,listOf(
            line("0/1",.67f,.92f),line("1/1",.65f,.06f),
            line("40",.54f,.83f),line("30",.54f,.24f)
        ),1.6f))
        assertEquals(ManaReading(0,1),b.ownMana)
        assertEquals(ManaReading(1,1),b.enemyMana)
        assertEquals(40,b.ownHealth)
        assertEquals(30,b.enemyHealth)
    }
    @Test fun readsExplicitDeckCountsOnly() {
        val board = CoachBoardReader.read(OcrFrame(1L, listOf(
            line("В вашей колоде осталось 19 карт", .6f, .8f),
            line("В колоде вашего противника", .7f, .35f), line("22 карты.", .7f, .375f),
            line("30", .6f, .1f)
        ), 1.6f))
        assertEquals(19, board.friendlyDeckCount)
        assertEquals(22, board.enemyDeckCount)
    }
    @Test fun rejectsAmbiguity() {
        val b=CoachBoardReader.read(OcrFrame(2L,listOf(
            line("9/2",.67f,.92f),line("40",.54f,.83f),line("2",.55f,.84f)
        ),1.6f))
        assertNull(b.ownMana)
        assertNull(b.ownHealth)
        assertNull(b.enemyMana)
        assertNull(b.enemyHealth)
    }
}
