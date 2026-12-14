package com.campusconnect.app.ui.chat

import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.testutil.FakeAuthRepository
import com.campusconnect.app.testutil.FakeChatRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.util.UiState
import com.google.firebase.Timestamp
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class InboxViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repository = FakeChatRepository(currentUid = "me")

    private fun chat(id: String, time: Long, unreadForMe: Long = 0, members: List<String> = listOf("me", "arif")) = Chat(
        id = id, contextTitle = "Item $id", participantIds = members,
        participantNames = members.associateWith { it.replaceFirstChar(Char::uppercase) },
        lastMessage = "hello", lastMessageAt = Timestamp(Date(time)), unread = mapOf("me" to unreadForMe)
    )

    private fun viewModel() = InboxViewModel(repository, FakeAuthRepository(currentUserId = "me"), offlineWaitMs = 1_000)
        .also { vm ->
            vm.state.observeForever {}
            vm.unreadTotal.observeForever {}
        }

    @Test fun showsMyConversations_mostRecentFirst() {
        repository.put(chat("old", time = 1_000))
        repository.put(chat("new", time = 2_000))
        repository.put(chat("others", time = 3_000, members = listOf("arif", "carol")))

        val state = viewModel().state.value as UiState.Success

        assertEquals(listOf("new", "old"), state.data.map { it.id })
    }

    @Test fun updatesLive_whenAMessageArrives() {
        repository.put(chat("a", time = 1_000))
        repository.put(chat("b", time = 2_000))
        val vm = viewModel()

        repository.put(chat("a", time = 3_000, unreadForMe = 1))

        assertEquals(listOf("a", "b"), (vm.state.value as UiState.Success).data.map { it.id })
        assertEquals(1, vm.unreadTotal.value)
    }

    @Test fun unreadTotal_addsUpMyUnreadMessages() {
        repository.put(chat("a", time = 1_000, unreadForMe = 2))
        repository.put(chat("b", time = 2_000, unreadForMe = 3))
        repository.put(chat("c", time = 3_000))
        assertEquals(5, viewModel().unreadTotal.value)
    }

    @Test fun noConversations_showsTheEmptyState() {
        val state = viewModel().state.value
        assertEquals(UiState.Empty(R.string.empty_inbox), state)
        assertEquals(0, viewModel().unreadTotal.value)
    }

    @Test fun nothingCachedOffline_waitsThenShowsTheOfflineError() {
        repository.fromCache.value = true
        val vm = viewModel()
        assertTrue(vm.state.value is UiState.Loading)

        main.dispatcher.scheduler.advanceTimeBy(1_001)

        assertEquals(UiState.Error(R.string.error_offline), vm.state.value)

        // Back online: the server's answer replaces the error.
        repository.put(chat("a", time = 1_000))
        repository.fromCache.value = false
        assertTrue(vm.state.value is UiState.Success)
    }

    @Test fun loadMore_asksForTwentyMore_onlyWhenThePageWasFull() {
        repeat(ChatRepository.PAGE_SIZE) { repository.put(chat("c$it", time = it.toLong())) }
        val vm = viewModel()
        vm.loadMore()
        assertEquals(listOf(ChatRepository.PAGE_SIZE, ChatRepository.PAGE_SIZE * 2), repository.inboxLimits)

        // 20 shown of a 40 window: nothing more to load.
        vm.loadMore()
        assertEquals(2, repository.inboxLimits.size)
    }
}
