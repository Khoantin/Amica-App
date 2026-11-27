package com.example.androidapp.pages.incominglocationsharing

import com.example.androidapp.data.IncomingLocationShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingShareLogicTest {
    private fun share(id: String, name: String = id) = IncomingLocationShare(ownerId = id, ownerDisplayName = name,
        hasPosition = true, latitude = 53.5, longitude = -113.5, accuracyM = 10.0, batteryPct = 50)

    @Test
    fun aShareThatDisappearsStaysAsEndedWithNoPosition() {
        val result = IncomingShareLogic.withEnded(listOf(share("a", "Amy"), share("b", "Ben")), listOf(share("b", "Ben")))
        assertEquals(listOf("a", "b"), result.map { it.ownerId })
        val ended = result.first()
        assertTrue(ended.ended)
        assertFalse(ended.hasPosition)
        assertEquals(0.0, ended.latitude, 0.0)
        assertNull(ended.accuracyM)
        assertNull(ended.batteryPct)
        assertEquals("Amy", ended.ownerDisplayName)
        assertFalse(result[1].ended)
    }

    @Test
    fun startingAgainReplacesTheEndedCard() {
        val ended = IncomingShareLogic.withEnded(listOf(share("a")), emptyList())
        val again = IncomingShareLogic.withEnded(ended, listOf(share("a")))
        assertEquals(1, again.size)
        assertFalse(again.single().ended)
    }

    @Test
    fun theFirstResultHasNothingEnded() {
        assertTrue(IncomingShareLogic.withEnded(emptyList(), listOf(share("a"))).none { it.ended })
    }
}
