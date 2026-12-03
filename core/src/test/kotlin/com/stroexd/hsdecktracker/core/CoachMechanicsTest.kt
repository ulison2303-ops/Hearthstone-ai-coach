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
}
