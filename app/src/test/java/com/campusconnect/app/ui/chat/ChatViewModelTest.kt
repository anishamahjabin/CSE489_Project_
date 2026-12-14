package com.campusconnect.app.ui.chat

import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.data.model.ChatMessage
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.Meetup
import com.campusconnect.app.data.model.OutgoingMessage
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.ChatRepository
import com.campusconnect.app.testutil.FakeAuthRepository
import com.campusconnect.app.testutil.FakeChatRepository
import com.campusconnect.app.testutil.FakeLostFoundRepository
import com.campusconnect.app.testutil.FakeMarketplaceRepository
import com.campusconnect.app.testutil.FakeUserRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ChatRow
import com.campusconnect.app.util.UiState
import com.google.firebase.Timestamp
import java.io.IOException
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ChatViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val chats = FakeChatRepository(currentUid = "me")
    private val marketplace = FakeMarketplaceRepository(currentUid = "me")
    private val lostFound = FakeLostFoundRepository(currentUid = "me")
    private val users = FakeUserRepository()
    private val now = 10_000_000L

    private val lampChat = Chat(
        id = "listing_lamp_me", contextType = Chat.CONTEXT_LISTING, contextId = "lamp", contextTitle = "Desk lamp",
        participantIds = listOf("me", "arif"), participantNames = mapOf("me" to "Nadia", "arif" to "Arif"),
        unread = mapOf("me" to 2L)
    )

    @Before fun setUp() {
        marketplace.listings["lamp"] = Listing(id = "lamp", title = "Desk lamp", sellerUid = "arif", sellerName = "Arif")
        marketplace.listings["mine"] = Listing(id = "mine", title = "My chair", sellerUid = "me", sellerName = "Nadia")
        lostFound.posts["keys"] = LostFoundPost(id = "keys", title = "Keys", ownerUid = "arif", ownerName = "Arif")
        users.users["me"] = User(uid = "me", name = "Nadia")
    }

    private fun viewModel(vararg args: Pair<String, String>) = ChatViewModel(
        SavedStateHandle(mapOf(*args)), chats, marketplace, lostFound, users, FakeAuthRepository(currentUserId = "me"),
        nowMs = { now }, offlineWaitMs = 1_000
    ).also { vm ->
        vm.state.observeForever {}
        vm.rows.observeForever {}
        vm.hasOlder.observeForever {}
    }

    private fun openLampChat(): ChatViewModel {
        chats.put(lampChat, text("m1", "arif", "Hi"), text("m2", "me", "Hello"))
        return viewModel(Router.ARG_CHAT_ID to lampChat.id)
    }

    private fun text(id: String, from: String, body: String) =
        ChatMessage(id = id, senderUid = from, text = body, createdAt = Timestamp(Date(now - 60_000)))

    private fun header(vm: ChatViewModel) = (vm.state.value as UiState.Success).data

    @Test fun existingChat_showsTheItemTheOtherPersonAndTheMessages() {
        val vm = openLampChat()

        val header = header(vm)
        assertEquals("Desk lamp", header.title)
        assertEquals("Arif", header.otherName)
        assertEquals("arif", header.otherUid)
        val messages = vm.rows.value.orEmpty().filterIsInstance<ChatRow.Message>()
        assertEquals(listOf("m1", "m2"), messages.map { it.message.id })
        assertEquals(listOf(false, true), messages.map { it.mine })
    }

    @Test fun visibleScreen_resetsMyUnread_andLeavingStopsViewing() {
        val vm = openLampChat()
        assertEquals(0, chats.markReadCount) // not visible yet

        vm.onScreenStarted()
        assertEquals(1, chats.markReadCount)
        assertEquals(0, chats.chats.value.getValue(lampChat.id).unreadFor("me"))

        vm.onScreenStopped()
        assertEquals(1, chats.stopViewingCount)
    }

    @Test fun messageSeller_opensANewConversationAboutTheListing() {
        val vm = viewModel(Router.ARG_CONTEXT_TYPE to Chat.CONTEXT_LISTING, Router.ARG_CONTEXT_ID to "lamp")

        assertEquals("listing_lamp_me", vm.chatId)
        assertEquals("Arif", header(vm).otherName)
        assertTrue(vm.rows.value.orEmpty().isEmpty())

        vm.sendText("  Is it still available?  ")

        assertEquals(listOf<OutgoingMessage>(OutgoingMessage.Text("Is it still available?")), chats.sent)
        val created = chats.chats.value.getValue("listing_lamp_me")
        assertEquals(listOf("me", "arif"), created.participantIds)
        assertEquals("Nadia", created.participantNames["me"])
        assertEquals(1, vm.rows.value.orEmpty().filterIsInstance<ChatRow.Message>().size)
        assertTrue(vm.sent.value?.getContentIfNotHandled() is OutgoingMessage.Text)
    }

    @Test fun messageAboutALostFoundPost_usesItsOwner() {
        val vm = viewModel(Router.ARG_CONTEXT_TYPE to Chat.CONTEXT_LOST_FOUND, Router.ARG_CONTEXT_ID to "keys")
        assertEquals("lostFound_keys_me", vm.chatId)
        assertEquals("Keys", header(vm).title)
        assertEquals("arif", header(vm).otherUid)
    }

    @Test fun myOwnOrMissingItem_cannotBeMessaged() {
        assertEquals(
            UiState.Error(R.string.error_not_found),
            viewModel(Router.ARG_CONTEXT_TYPE to Chat.CONTEXT_LISTING, Router.ARG_CONTEXT_ID to "mine").state.value
        )
        assertEquals(
            UiState.Error(R.string.error_not_found),
            viewModel(Router.ARG_CONTEXT_TYPE to Chat.CONTEXT_LISTING, Router.ARG_CONTEXT_ID to "gone").state.value
        )
    }

    @Test fun blankOrTooLongText_isNotSent() {
        val vm = openLampChat()
        vm.sendText("   ")
        assertTrue(chats.sent.isEmpty())

        vm.sendText("x".repeat(ChatMessage.MAX_TEXT_LENGTH + 1))
        assertTrue(chats.sent.isEmpty())
        assertEquals(R.string.chat_error_too_long, vm.message.value?.getContentIfNotHandled())
    }

    @Test fun failedSend_offersRetry_withTheSameMessage() {
        val vm = openLampChat()
        chats.failWith = IOException("offline")

        vm.sendText("Hello?")

        val failure = vm.failed.value?.getContentIfNotHandled()
        assertEquals(OutgoingMessage.Text("Hello?"), failure?.message)
        assertEquals(false, vm.sending.value)

        chats.failWith = null
        vm.retrySend(failure!!.message)
        assertEquals(listOf<OutgoingMessage>(OutgoingMessage.Text("Hello?")), chats.sent)
    }

    @Test fun meetupProposal_needsACampusPlaceAndAFutureTime() {
        val vm = openLampChat()

        vm.proposeMeetup("My dorm", now + 3_600_000)
        assertEquals(R.string.meetup_error_location, vm.message.value?.getContentIfNotHandled())
        vm.proposeMeetup("Library", now - 1)
        assertEquals(R.string.meetup_error_past, vm.message.value?.getContentIfNotHandled())
        assertTrue(chats.sent.isEmpty())

        vm.proposeMeetup("Library", now + 3_600_000)
        val sent = chats.sent.single() as OutgoingMessage.MeetupProposal
        assertEquals("Library", sent.location)
        assertEquals(now + 3_600_000, sent.startTime.toDate().time)
    }

    @Test fun onlyTheOtherPersonsPendingProposal_canBeAnswered() {
        val proposal = { id: String, from: String, status: String ->
            ChatMessage(
                id = id, senderUid = from, type = ChatMessage.TYPE_MEETUP,
                meetup = Meetup("Library", Timestamp(Date(now + 3_600_000)), status), createdAt = Timestamp(Date(now))
            )
        }
        val theirs = proposal("p1", "arif", Meetup.STATUS_PENDING)
        val mine = proposal("p2", "me", Meetup.STATUS_PENDING)
        val answered = proposal("p3", "arif", Meetup.STATUS_DECLINED)
        chats.put(lampChat, theirs, mine, answered)
        val vm = viewModel(Router.ARG_CHAT_ID to lampChat.id)

        vm.answerMeetup(mine, accept = true)
        vm.answerMeetup(answered, accept = true)
        assertTrue(chats.answers.isEmpty())

        vm.answerMeetup(theirs, accept = true)
        assertEquals(listOf("p1" to true), chats.answers)
        assertEquals(R.string.meetup_accepted_toast, vm.message.value?.getContentIfNotHandled())
        val card = vm.rows.value.orEmpty().filterIsInstance<ChatRow.Message>().first { it.message.id == "p1" }
        assertEquals(Meetup.STATUS_ACCEPTED, card.message.meetup?.status)
    }

    @Test fun newConversation_isReadFromThePhoneUntilTheServerHasIt() {
        chats.put(lampChat, text("m1", "me", "Hi"))
        chats.pendingWrites.value = true
        val vm = viewModel(Router.ARG_CHAT_ID to lampChat.id)
        assertEquals(listOf(ChatRepository.MESSAGES_PAGE_SIZE to true), chats.messageCalls)

        chats.pendingWrites.value = false
        assertEquals(ChatRepository.MESSAGES_PAGE_SIZE to false, chats.messageCalls.last())

        // A later send marks the conversation pending again: it stays on the server listener.
        chats.pendingWrites.value = true
        assertEquals(2, chats.messageCalls.size)
        assertEquals(1, vm.rows.value.orEmpty().filterIsInstance<ChatRow.Message>().size)
    }

    @Test fun loadOlder_widensTheWindow_onlyWhenItWasFull() {
        val many = (1..ChatRepository.MESSAGES_PAGE_SIZE).map { text("m$it", "arif", "#$it") }.toTypedArray()
        chats.put(lampChat, *many)
        val vm = viewModel(Router.ARG_CHAT_ID to lampChat.id)
        assertEquals(true, vm.hasOlder.value)

        vm.loadOlder()
        assertEquals(ChatRepository.MESSAGES_PAGE_SIZE * 2, chats.messageCalls.last().first)
        assertEquals(false, vm.hasOlder.value)

        val calls = chats.messageCalls.size
        vm.loadOlder()
        assertEquals(calls, chats.messageCalls.size)
    }

    @Test fun offlineWithNothingCached_showsTheOfflineError() {
        chats.fromCache.value = true
        val vm = viewModel(Router.ARG_CHAT_ID to "listing_unknown_me")
        assertTrue(vm.state.value is UiState.Loading)

        main.dispatcher.scheduler.advanceTimeBy(1_001)

        assertEquals(UiState.Error(R.string.error_offline), vm.state.value)
        assertNull(vm.failed.value)
    }
}
