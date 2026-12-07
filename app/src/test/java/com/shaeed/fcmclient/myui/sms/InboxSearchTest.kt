package com.shaeed.fcmclient.myui.sms

import com.shaeed.fcmclient.data.MessageEntity
import com.shaeed.fcmclient.data.MessageType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the pure search helpers backing the Inbox search UI. */
class InboxSearchTest {

    private fun convo(
        sender: String,
        normalized: String = sender,
        body: String = "hello",
        timestamp: Long = 1000L
    ) = MessageEntity(
        threadId = 1L,
        sender = sender,
        senderNormalized = normalized,
        body = body,
        timestamp = timestamp,
        type = MessageType.INCOMING_GSM
    )

    private val conversations = listOf(
        convo("+911234567890"),
        convo("+919876543210"),
        convo("VM-HDFCBK")
    )
    private val phonebook = mapOf(
        "+911234567890" to "Alice Smith",
        "+919876543210" to "Bob Jones"
    )

    @Test
    fun filterConversations_blankQuery_returnsEmpty() {
        assertTrue(filterConversations(conversations, phonebook, "").isEmpty())
        assertTrue(filterConversations(conversations, phonebook, "   ").isEmpty())
    }

    @Test
    fun filterConversations_matchesContactNameIgnoringCase() {
        val result = filterConversations(conversations, phonebook, "alice")
        assertEquals(1, result.size)
        assertEquals("+911234567890", result[0].senderNormalized)
    }

    @Test
    fun filterConversations_matchesPartialPhoneNumber() {
        val result = filterConversations(conversations, phonebook, "98765")
        assertEquals(1, result.size)
        assertEquals("+919876543210", result[0].senderNormalized)
    }

    @Test
    fun filterConversations_matchesAlphanumericSenderWithoutContact() {
        val result = filterConversations(conversations, phonebook, "hdfc")
        assertEquals(1, result.size)
        assertEquals("VM-HDFCBK", result[0].sender)
    }

    @Test
    fun filterConversations_trimsQuery() {
        assertEquals(1, filterConversations(conversations, phonebook, "  Bob  ").size)
    }

    @Test
    fun filterConversations_noMatch_returnsEmpty() {
        assertTrue(filterConversations(conversations, phonebook, "zzz").isEmpty())
    }

    @Test
    fun filterConversations_doesNotMatchMessageBody() {
        // Bodies are searched in the database, not here.
        assertTrue(filterConversations(conversations, phonebook, "hello").isEmpty())
    }

    @Test
    fun matchSnippet_shortBodyReturnedWhole() {
        assertEquals("Your OTP is 1234", matchSnippet("Your OTP is 1234", "OTP"))
    }

    @Test
    fun matchSnippet_windowsAroundMatchDeepInLongBody() {
        val body = "a".repeat(200) + "needle" + "b".repeat(200)
        val snippet = matchSnippet(body, "needle", radius = 10)

        assertEquals("…" + "a".repeat(10) + "needle" + "b".repeat(10) + "…", snippet)
    }

    @Test
    fun matchSnippet_matchAtStart_hasNoLeadingEllipsis() {
        val snippet = matchSnippet("needle in a haystack that keeps going on and on", "needle", radius = 5)
        assertTrue(snippet.startsWith("needle"))
        assertTrue(snippet.endsWith("…"))
    }

    @Test
    fun matchSnippet_isCaseInsensitive() {
        val body = "x".repeat(100) + "OTP code"
        assertTrue(matchSnippet(body, "otp", radius = 5).contains("OTP code"))
    }

    @Test
    fun matchSnippet_noMatch_fallsBackToPrefix() {
        val body = "c".repeat(100)
        assertEquals("c".repeat(20), matchSnippet(body, "zzz", radius = 10))
    }

    @Test
    fun matchSnippet_blankQuery_fallsBackToPrefix() {
        assertEquals("hello", matchSnippet("hello", "", radius = 10))
    }
}
