package com.example.androidapp.security.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoicePhrasesTest {
    private val good = "purple lantern by the river"

    @Test
    fun aDistinctivePhraseIsAccepted() {
        assertNull(VoicePhrases.duressError(good))
        assertNull(VoicePhrases.duressError("  Purple,  LANTERN river! "))
        assertNull(VoicePhrases.duressError("how is your purple umbrella"))
    }

    @Test
    fun shortOrRepeatedPhrasesAreRejected() {
        for (phrase in listOf("", "   ", "help", "purple lantern", "...", "purple purple purple", "lantern river lantern river"))
            assertNotNull(phrase, VoicePhrases.duressError(phrase))
        assertNotNull(VoicePhrases.duressError("purple lantern " + "x".repeat(120)))
    }

    @Test
    fun everydayPhrasesAreRejected() {
        for (phrase in listOf("hello how are you", "Hello, how are you?", "how are you doing today", "what's the weather like",
            "what is the weather today", "is it going to rain tomorrow", "good morning everyone", "thank you so much", "see you later"))
            assertNotNull(phrase, VoicePhrases.duressError(phrase))
    }

    @Test
    fun theUnlockPhraseCanNeverSendAnAlert() {
        assertNotNull(VoicePhrases.duressError("Clear skies ahead"))
        assertTrue(VoicePhrases(duress = "clear skies ahead").usable().isEmpty())
    }

    @Test
    fun eachPhraseIsOptional() {
        assertNull(VoicePhrases().validationError())
        assertNull(VoicePhrases(duress = good).validationError())
        assertNull(VoicePhrases(access = "open my garden gate").validationError())
        assertEquals(setOf(VoicePhraseKind.DURESS), VoicePhrases(duress = good).usable().keys)
        assertTrue(VoicePhrases().usable().isEmpty())
    }

    @Test
    fun phrasesMustDiffer() {
        assertNotNull(VoicePhrases(access = good, duress = "Purple lantern, by the river").validationError())
        assertNotNull(VoicePhrases(duress = good, cancel = good).validationError())
        assertNull(VoicePhrases("open my garden gate", good, "close my garden gate").validationError())
    }

    @Test
    fun aWeakAlertPhraseFromAnEarlierVersionDoesNotBreakUnlocking() {
        val old = VoicePhrases("open my garden gate", "hello how are you", "close my garden gate")
        assertEquals(setOf(VoicePhraseKind.ACCESS, VoicePhraseKind.CANCEL), old.usable().keys)
    }
}
