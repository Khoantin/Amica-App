package com.example.androidapp.pages.resources

import org.junit.Assert.assertEquals
import org.junit.Test

class ResourceFiltersTest {
    private data class R(val need: String, val methods: List<String>, val open24x7: Boolean)

    private val resources = listOf(
        R("HOUSING", listOf("PHONE"), true),
        R("HOUSING", listOf("WEBSITE"), false),
        R("GENERAL", listOf("PHONE"), false),
        R("CONVERSATION", listOf("PHONE", "TEXT"), true)
    )

    private fun count(need: String = "All", method: String = "All", only24x7: Boolean = false) =
        resources.count { ResourceFilters.matches(it.need, it.methods, it.open24x7, need, method, only24x7, "All") }

    @Test
    fun noFiltersShowsEverything() = assertEquals(4, count())

    @Test
    fun only24x7HidesOthers() = assertEquals(2, count(only24x7 = true))

    @Test
    fun only24x7CombinesWithNeedAndContact() {
        assertEquals(1, count(need = "HOUSING", only24x7 = true))
        assertEquals(2, count(method = "PHONE", only24x7 = true))
        assertEquals(0, count(need = "GENERAL", only24x7 = true))
    }
}
