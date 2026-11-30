package com.example.androidapp.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class MessagingLogicTest {

    private val me = "user1"

    private fun link(id: String, userId: String, supportId: String, status: String) =
        SupportLink(id, userId, supportId, status)

    private fun doc(
        id: String,
        userId: String,
        supportId: String,
        names: Map<String, String> = emptyMap(),
        last: String = "",
        at: Long? = null,
        unread: Map<String, Int> = emptyMap()
    ) = ConversationDoc(id, userId, supportId, names, last, at, unread)

    @Test
    fun inboxOnlyContainsAcceptedLinksInvolvingMe() {
        val links = listOf(
            link("user1_s1", "user1", "s1", "accepted"),
            link("user1_s2", "user1", "s2", "pending"),
            link("user1_s3", "user1", "s3", "rejected"),
            link("other_s4", "other", "s4", "accepted")
        )
        val inbox = buildInbox(me, links, emptyList())
        assertEquals(listOf("user1_s1"), inbox.map { it.id })
    }

    @Test
    fun inboxUsesConversationDataAndUnreadForMe() {
        val links = listOf(link("user1_s1", "user1", "s1", "accepted"))
        val docs = listOf(
            doc(
                "user1_s1", "user1", "s1",
                names = mapOf("s1" to "Sam"),
                last = "Hello",
                at = 1000L,
                unread = mapOf("user1" to 3, "s1" to 9)
            )
        )
        val row = buildInbox(me, links, docs).single()
        assertEquals("Sam", row.otherName)
        assertEquals("s1", row.otherUserId)
        assertEquals("Hello", row.lastMessage)
        assertEquals(3, row.unreadCount)
    }

    @Test
    fun inboxFallsBackToRoleLabelWhenNameUnknown() {
        val asUser = buildInbox("user1", listOf(link("user1_s1", "user1", "s1", "accepted")), emptyList())
        assertEquals("Support contact", asUser.single().otherName)

        val asSupport = buildInbox("s1", listOf(link("user1_s1", "user1", "s1", "accepted")), emptyList())
        assertEquals("User", asSupport.single().otherName)
        assertEquals("user1", asSupport.single().otherUserId)
    }

    @Test
    fun inboxSortsNewestFirstAndEmptyConversationsLast() {
        val links = listOf(
            link("user1_a", "user1", "a", "accepted"),
            link("user1_b", "user1", "b", "accepted"),
            link("user1_c", "user1", "c", "accepted")
        )
        val docs = listOf(
            doc("user1_a", "user1", "a", at = 100L, last = "old"),
            doc("user1_b", "user1", "b", at = 200L, last = "new")
        )
        assertEquals(listOf("user1_b", "user1_a", "user1_c"), buildInbox(me, links, docs).map { it.id })
    }

    @Test
    fun duplicateLinksProduceOneRow() {
        val l = link("user1_s1", "user1", "s1", "accepted")
        assertEquals(1, buildInbox(me, listOf(l, l), emptyList()).size)
    }

    @Test
    fun messageValidation() {
        assertFalse(isValidMessage(""))
        assertFalse(isValidMessage("   \n "))
        assertTrue(isValidMessage(" hi "))
        assertTrue(isValidMessage("a".repeat(MAX_MESSAGE_LENGTH)))
        assertFalse(isValidMessage("a".repeat(MAX_MESSAGE_LENGTH + 1)))
    }

    @Test
    fun previewCollapsesWhitespaceAndTruncates() {
        assertEquals("a b c", previewOf("  a \n b   c "))
        assertEquals(100, previewOf("x".repeat(500)).length)
    }

    @Test
    fun unreadBadgeCapsAt99() {
        assertEquals("5", formatUnread(5))
        assertEquals("99", formatUnread(99))
        assertEquals("99+", formatUnread(100))
    }

    @Test
    fun timeFormatShowsDateOnlyForOtherDays() {
        val zone = ZoneId.of("UTC")
        val now = ZonedDateTime.of(2026, 11, 3, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val sameDay = ZonedDateTime.of(2026, 11, 3, 9, 5, 0, 0, zone).toInstant().toEpochMilli()
        val earlier = ZonedDateTime.of(2026, 11, 1, 9, 5, 0, 0, zone).toInstant().toEpochMilli()

        val today = formatMessageTime(sameDay, now, zone, Locale.US)
        val other = formatMessageTime(earlier, now, zone, Locale.US)

        assertTrue(today.contains("9:05"))
        assertFalse(today.contains("Nov"))
        assertTrue(other.contains("Nov 1"))
    }

    // ---------------- archive / delete for me / filters ----------------

    private fun convo(id: String, name: String, at: Long?, otherIsSupport: Boolean = true) =
        ChatConversation(id, "other", name, "", at, 0, otherIsSupport)

    private fun message(id: String, at: Long, pending: Boolean = false) =
        ChatMessage(id, "x", "hi", at, isMine = false, isPending = pending)

    @Test
    fun contactTypeFollowsWhoIsSupportOnTheLink() {
        val link = listOf(link("user1_s1", "user1", "s1", "accepted"))
        assertEquals(ContactType.SUPPORT, buildInbox("user1", link, emptyList()).single().contactType())
        assertEquals(ContactType.USER, buildInbox("s1", link, emptyList()).single().contactType())
    }

    @Test
    fun deletedConversationStaysHiddenUntilANewerMessage() {
        val prefs = ConversationPrefs(clearedAtMillis = 100)
        assertFalse(isClearedForMe(convo("a", "A", 50), null))
        assertTrue(isClearedForMe(convo("a", "A", 100), prefs))
        assertTrue(isClearedForMe(convo("a", "A", null), prefs))
        assertFalse(isClearedForMe(convo("a", "A", 101), prefs))
    }

    @Test
    fun visibleMessagesHidesOnlyMessagesUpToTheClear() {
        val messages = listOf(message("old", 90), message("edge", 100), message("new", 110),
            message("sending", 50, pending = true))
        assertEquals(messages, visibleMessages(messages, null))
        assertEquals(listOf("new", "sending"), visibleMessages(messages, 100).map { it.id })
    }

    @Test
    fun filterInboxSplitsArchivedAndAppliesTypeAndSearch() {
        val list = listOf(
            convo("a", "Alex", 10),
            convo("b", "Blake", 20, otherIsSupport = false),
            convo("c", "Casey", 30),
            convo("d", "Drew", 40)
        )
        val prefs = mapOf(
            "c" to ConversationPrefs(archived = true),
            "d" to ConversationPrefs(clearedAtMillis = 50)
        )
        assertEquals(listOf("a", "b"), filterInbox(list, prefs, false, null, "").map { it.id })
        assertEquals(listOf("c"), filterInbox(list, prefs, true, null, "").map { it.id })
        assertEquals(listOf("b"), filterInbox(list, prefs, false, ContactType.USER, "").map { it.id })
        assertEquals(listOf("a"), filterInbox(list, prefs, false, null, " ale ").map { it.id })
    }

    // ---------------- offline ----------------

    private fun message(mine: Boolean, pending: Boolean) =
        ChatMessage(id = "m", senderId = if (mine) "me" else "them", text = "hi", createdAtMillis = 1L, isMine = mine, isPending = pending)

    @Test
    fun myQueuedMessageSaysWaitingToSendUntilTheServerHasIt() {
        assertEquals("Waiting to send…", pendingLabel(message(mine = true, pending = true)))
        // Confirmed: back to its time.
        assertEquals(null, pendingLabel(message(mine = true, pending = false)))
        // Never on theirs.
        assertEquals(null, pendingLabel(message(mine = false, pending = true)))
    }

    @Test
    fun aFileIsHeldBackOnlyWhenKnownToBeOffline() {
        assertTrue(attachmentBlockedOffline(hasAttachment = true, internet = false))
        assertFalse(attachmentBlockedOffline(hasAttachment = true, internet = true))
        assertFalse(attachmentBlockedOffline(hasAttachment = true, internet = null))
        // Text alone is queued by Firestore, so it always goes.
        assertFalse(attachmentBlockedOffline(hasAttachment = false, internet = false))
    }
}
