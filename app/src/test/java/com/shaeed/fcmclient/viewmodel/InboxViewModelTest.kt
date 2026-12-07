package com.shaeed.fcmclient.viewmodel

import com.shaeed.fcmclient.data.FakeMessageRepository
import com.shaeed.fcmclient.data.MessageEntity
import com.shaeed.fcmclient.data.MessageType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    private fun msg(
        sender: String,
        timestamp: Long = 1000L,
        body: String = "hello",
        id: Long = 0L
    ) = MessageEntity(
        id = id,
        threadId = 1L,
        sender = sender,
        senderNormalized = sender,
        body = body,
        timestamp = timestamp,
        type = MessageType.INCOMING_GSM
    )

    @Test
    fun conversations_emitsConversationListFromRepository() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999"), msg("+91888", 2000L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.conversations.collect {} }
        advanceUntilIdle()

        assertEquals(2, vm.conversations.value.size)
        job.cancel()
    }

    @Test
    fun deleteMessages_delegatesToRepository() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999"), msg("+91888", 2000L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.conversations.collect {} }
        vm.deleteMessages("+91999")
        advanceUntilIdle()

        assertFalse(repo.deletedSenders.isEmpty())
        assertEquals("+91999", repo.deletedSenders[0])
        assertEquals(1, vm.conversations.value.size)
        assertEquals("+91888", vm.conversations.value[0].senderNormalized)
        job.cancel()
    }

    @Test
    fun deleteMessages_doesNotAffectOtherSenders() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999"), msg("+91888", 2000L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.conversations.collect {} }
        vm.deleteMessages("+91999")
        advanceUntilIdle()

        assertEquals(1, vm.conversations.value.size)
        assertEquals("+91888", vm.conversations.value[0].senderNormalized)
        job.cancel()
    }

    @Test
    fun searchResults_blankQuery_isEmpty() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999", body = "Your OTP is 1234", id = 1L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.searchResults.collect {} }
        advanceUntilIdle()

        assertTrue(vm.searchResults.value.messages.isEmpty())
        job.cancel()
    }

    @Test
    fun searchResults_whitespaceOnlyQuery_isEmpty() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999", body = "Your OTP is 1234", id = 1L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.searchResults.collect {} }
        vm.onSearchQueryChange("   ")
        advanceUntilIdle()

        assertTrue(vm.searchResults.value.messages.isEmpty())
        job.cancel()
    }

    @Test
    fun searchResults_matchingQuery_returnsMatchingMessages() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(
            msg("+91999", body = "Your OTP is 1234", id = 1L),
            msg("+91888", body = "Lunch at noon?", id = 2L)
        ))
        val vm = InboxViewModel(repo)

        val job = launch { vm.searchResults.collect {} }
        vm.onSearchQueryChange("otp")
        advanceUntilIdle()

        assertEquals(1, vm.searchResults.value.messages.size)
        assertEquals("Your OTP is 1234", vm.searchResults.value.messages[0].body)
        job.cancel()
    }

    @Test
    fun searchResults_queryIsTrimmedBeforeSearching() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999", body = "Your OTP is 1234", id = 1L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.searchResults.collect {} }
        vm.onSearchQueryChange("  OTP  ")
        advanceUntilIdle()

        assertEquals(1, vm.searchResults.value.messages.size)
        job.cancel()
    }

    @Test
    fun onSearchQueryChange_exposesRawQuery() = runTest {
        val vm = InboxViewModel(FakeMessageRepository())

        vm.onSearchQueryChange("hel")

        assertEquals("hel", vm.searchQuery.value)
    }

    @Test
    fun clearSearchQuery_resetsQueryButKeepsSearchOpen() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999", body = "Your OTP is 1234", id = 1L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.searchResults.collect {} }
        vm.openSearch()
        vm.onSearchQueryChange("otp")
        advanceUntilIdle()
        assertEquals(1, vm.searchResults.value.messages.size)

        vm.clearSearchQuery()
        advanceUntilIdle()

        assertEquals("", vm.searchQuery.value)
        assertTrue(vm.isSearchActive.value)
        assertTrue(vm.searchResults.value.messages.isEmpty())
        job.cancel()
    }

    @Test
    fun openSearch_activatesSearch() {
        val vm = InboxViewModel(FakeMessageRepository())
        assertFalse(vm.isSearchActive.value)

        vm.openSearch()

        assertTrue(vm.isSearchActive.value)
    }

    @Test
    fun closeSearch_resetsActiveStateAndQueryAndResults() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999", body = "Your OTP is 1234", id = 1L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.searchResults.collect {} }
        vm.openSearch()
        vm.onSearchQueryChange("otp")
        advanceUntilIdle()
        assertEquals(1, vm.searchResults.value.messages.size)

        vm.closeSearch()
        advanceUntilIdle()

        assertFalse(vm.isSearchActive.value)
        assertEquals("", vm.searchQuery.value)
        assertTrue(vm.searchResults.value.messages.isEmpty())
        job.cancel()
    }

    @Test
    fun searchResults_carryTheTrimmedQueryTheyWereProducedFor() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999", body = "Your OTP is 1234", id = 1L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.searchResults.collect {} }
        vm.onSearchQueryChange("  OTP ")
        advanceUntilIdle()

        assertEquals("OTP", vm.searchResults.value.query)
        job.cancel()
    }

    @Test
    fun searchResults_noMatch_isEmpty() = runTest {
        val repo = FakeMessageRepository()
        repo.emit(listOf(msg("+91999", body = "Your OTP is 1234", id = 1L)))
        val vm = InboxViewModel(repo)

        val job = launch { vm.searchResults.collect {} }
        vm.onSearchQueryChange("zzz")
        advanceUntilIdle()

        assertTrue(vm.searchResults.value.messages.isEmpty())
        job.cancel()
    }
}
