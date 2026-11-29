package com.example.androidapp.pages.notes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteChecklistTest {

    private val content = "Things to bring.\n[x] Keys\n\n[ ] Documents\n[X] Phone"

    @Test
    fun itemsKeepTheirLinePositionAndState() {
        assertEquals(
            listOf(
                NoteChecklist.Item(1, "Keys", true),
                NoteChecklist.Item(3, "Documents", false),
                NoteChecklist.Item(4, "Phone", true)
            ),
            NoteChecklist.items(content)
        )
    }

    @Test
    fun itemPositionsMatchTheLineTheViewModelToggles() {
        NoteChecklist.items(content).forEach { item ->
            assertTrue(content.lines()[item.lineIndex].endsWith("] ${item.text}"))
        }
    }

    @Test
    fun bodyLeavesOutChecklistLines() {
        assertEquals("Things to bring.", NoteChecklist.body(content))
        assertEquals("", NoteChecklist.body("[ ] Only\n[x] items"))
    }

    @Test
    fun plainNotesHaveNoItemsAndKeepTheirText() {
        val plain = "Line one\n\nLine two [x] mid-line"
        assertTrue(NoteChecklist.items(plain).isEmpty())
        assertEquals(plain, NoteChecklist.body(plain))
    }

    @Test
    fun previewNeverShowsMarkers() {
        listOf(content, "[ ] Only\n[x] items", "Text\n[ ]", "[ ]").forEach {
            val preview = NoteChecklist.preview(it)
            assertFalse(preview, preview.contains("[ ]") || preview.contains("[x]"))
        }
        assertEquals("Only, items", NoteChecklist.preview("[ ] Only\n[x] items"))
    }
}
