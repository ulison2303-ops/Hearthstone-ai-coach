package com.stroexd.hsdecktracker.core

import com.stroexd.hsdecktracker.core.cards.Card
import com.stroexd.hsdecktracker.core.cards.CardDatabase
import com.stroexd.hsdecktracker.core.cards.HsClass
import com.stroexd.hsdecktracker.core.tracker.CoachMechanics
import com.stroexd.hsdecktracker.core.tracker.TrackerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoachMechanicsTest {
    private val secret = Card(dbfId=1,id="TEST_SECRET",name="Test Secret",type="SPELL",cardClass="MAGE",set="CORE",collectible=true,mechanics=listOf("SECRET"))
    private val other = secret.copy(dbfId=2,id="TEST_OTHER",name="Other Secret",cardClass="HUNTER")
    private val db = CardDatabase(listOf(secret,other))
    private val state = TrackerState.empty(1L).copy(opponentClass=HsClass.MAGE)
    @Test fun hidesInactiveAndUnknownSecrets() {
        assertTrue(CoachMechanics.activeSecretCandidates(null,state,db){true}.isEmpty())
        assertTrue(CoachMechanics.activeSecretCandidates(0,state,db){true}.isEmpty())
    }
    @Test fun filtersActiveCandidates() {
        assertEquals(listOf(secret),CoachMechanics.activeSecretCandidates(1,state,db){true})
        assertTrue(CoachMechanics.activeSecretCandidates(1,state,db){false}.isEmpty())
    }
    @Test fun drawsDoNotCountAsOpponentPlays() {
        assertTrue(CoachMechanics.observedOpponentMechanics(state.copy(drawHistory=listOf(1)),db).isEmpty())
        assertEquals(1,CoachMechanics.observedOpponentMechanics(state.copy(opponentCards=listOf(1)),db)["SECRET"])
    }
    @Test fun progressIsHiddenUntilRelevantAndDeduplicatesPieces() {
        val piece = Card(dbfId=3,id="DMF_254t1",name="Piece",type="SPELL")
        val second = piece.copy(dbfId=4,id="DMF_254t2")
        val piecesDb = CardDatabase(listOf(piece,second))
        assertTrue(CoachMechanics.opponentProgress(state,piecesDb).isEmpty())
        val progress = CoachMechanics.opponentProgress(state.copy(opponentCards=listOf(3,3,4)),piecesDb).single()
        assertEquals(2,progress.observed)
        assertEquals(4,progress.target)
        assertTrue(CoachMechanics.opponentProgress(state.copy(drawHistory=listOf(3)),piecesDb).isEmpty())
    }
}
