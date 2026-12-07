package com.example.androidapp.pages.resources

import com.example.androidapp.pages.resources.SituationNeed.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SituationLogicTest {
    @Test
    fun chipsMapToResourceNeeds() {
        assertEquals(setOf("HOUSING", "CONVERSATION", "ESSENTIALS"),
            SituationLogic.resourceNeeds(setOf(SAFE_PLACE, SOMEONE_TO_TALK_TO, ESSENTIALS)))
    }

    @Test
    fun legalAndChildrenMapToGeneral() {
        assertEquals(setOf("GENERAL"), SituationLogic.resourceNeeds(setOf(LEGAL_HELP, CHILDRENS_SAFETY)))
    }

    @Test
    fun ratherNotSayOrNothingMeansNoSuggestion() {
        assertTrue(SituationLogic.resourceNeeds(setOf(RATHER_NOT_SAY)).isEmpty())
        assertTrue(SituationLogic.resourceNeeds(emptySet()).isEmpty())
    }

    @Test
    fun ratherNotSayIsExclusive() {
        val picked = SituationLogic.toggle(setOf(SAFE_PLACE, LEGAL_HELP), RATHER_NOT_SAY)
        assertEquals(setOf(RATHER_NOT_SAY), picked)
        assertEquals(setOf(ESSENTIALS), SituationLogic.toggle(picked, ESSENTIALS))
    }

    @Test
    fun toggleUnticks() {
        assertEquals(setOf(SAFE_PLACE), SituationLogic.toggle(setOf(SAFE_PLACE, ESSENTIALS), ESSENTIALS))
    }

    @Test
    fun rankPutsSuggestedFirstAndKeepsOrder() {
        val items = listOf("a" to "GENERAL", "b" to "HOUSING", "c" to "ESSENTIALS", "d" to "HOUSING")
        val ranked = SituationLogic.rank(items, setOf("HOUSING")) { it.second }.map { it.first }
        assertEquals(listOf("b", "d", "a", "c"), ranked)
    }

    @Test
    fun encodeDecodeRoundTripsAndDropsUnknown() {
        val chips = setOf(LEGAL_HELP, SAFE_PLACE)
        assertEquals(chips, SituationLogic.decode(SituationLogic.encode(chips)))
        assertEquals(setOf(SAFE_PLACE), SituationLogic.decode(listOf("SAFE_PLACE", "SOMETHING_NEW")))
    }

    @Test
    fun suggestedFilterKeepsOnlyMatchingNeeds() {
        fun shown(need: String, suggested: Set<String>) =
            ResourceFilters.matches(need, listOf("PHONE"), false, "All", "All", false, "All", suggested)
        assertTrue(shown("HOUSING", setOf("HOUSING")))
        assertTrue(!shown("GENERAL", setOf("HOUSING")))
        assertTrue(shown("GENERAL", emptySet()))
    }
}
