package com.campusconnect.app.ui.lostfound

import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Claim
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.Chat
import com.campusconnect.app.testutil.FakeAuthRepository
import com.campusconnect.app.testutil.FakeChatRepository
import com.campusconnect.app.testutil.FakeLostFoundRepository
import com.campusconnect.app.testutil.FakeUserRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.UiState
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LostFoundDetailViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repository = FakeLostFoundRepository(currentUid = "me")
    private val users = FakeUserRepository()
    private val chats = FakeChatRepository(currentUid = "me")

    private val foundByOther = LostFoundPost(
        id = "found", type = LostFoundPost.TYPE_FOUND, title = "Black wallet", category = "Wallet",
        locationName = "Library", ownerUid = "finder", proofQuestion = "Name on the card?", photoCount = 1,
        description = "black leather wallet"
    )
    private val lostByMe = LostFoundPost(
        id = "lost", type = LostFoundPost.TYPE_LOST, title = "Black leather wallet", category = "Wallet",
        locationName = "Library", ownerUid = "me", description = "black leather wallet"
    )

    @Before fun setUp() {
        repository.posts[foundByOther.id] = foundByOther
        repository.posts[lostByMe.id] = lostByMe
        repository.photos[foundByOther.id] = listOf("photo-1")
        users.publicProfiles["finder"] = PublicProfile(uid = "finder", name = "Arif")
    }

    private fun viewModel(postId: String) = LostFoundDetailViewModel(
        SavedStateHandle(mapOf(Router.ARG_POST_ID to postId)), repository, users, FakeAuthRepository(currentUserId = "me"), chats
    )

    private fun detail(vm: LostFoundDetailViewModel) = (vm.state.value as UiState.Success).data

    @Test fun othersCanClaimAFoundPost() {
        val vm = viewModel("found")
        val detail = detail(vm)
        assertFalse(detail.isOwner)
        assertTrue(detail.canClaim)
        assertEquals(listOf("photo-1"), vm.photos.value)
        assertEquals("Arif", vm.owner.value?.name)
    }

    @Test fun lostPostsCannotBeClaimed() {
        repository.currentUid = "someone-else"
        val vm = LostFoundDetailViewModel(
            SavedStateHandle(mapOf(Router.ARG_POST_ID to "lost")), repository, users,
            FakeAuthRepository(currentUserId = "someone-else"), chats
        )
        assertFalse(detail(vm).canClaim)
    }

    @Test fun submitClaim_marksPendingAndHidesTheButton() {
        val vm = viewModel("found")
        val before = ContentChanges.version(ContentChanges.Topic.LOST_FOUND)

        vm.submitClaim("Nadia Rahman")

        val detail = detail(vm)
        assertEquals(Claim.STATUS_PENDING, detail.myClaim?.status)
        assertEquals(LostFoundPost.STATUS_CLAIM_PENDING, detail.post.status)
        assertFalse(detail.canClaim)
        assertEquals(R.string.lf_claim_sent, vm.message.value?.getContentIfNotHandled())
        assertEquals(before + 1, ContentChanges.version(ContentChanges.Topic.LOST_FOUND))
        assertEquals(false, vm.busy.value)
    }

    @Test fun blankAnswer_isNotSent() {
        val vm = viewModel("found")
        vm.submitClaim("   ")
        assertNull(repository.claims["found"])
    }

    @Test fun ownerSeesClaimsAndApproves() {
        val mine = foundByOther.copy(ownerUid = "me")
        repository.posts["found"] = mine
        repository.claims["found"] = mutableMapOf(
            "arif" to Claim(claimantUid = "arif", claimantName = "Arif", answer = "Nadia", status = Claim.STATUS_PENDING)
        )
        val vm = viewModel("found")
        assertTrue(detail(vm).isOwner)
        assertEquals(1, detail(vm).claims.size)
        assertFalse(detail(vm).canClaim)

        vm.decideClaim("arif", approve = true)

        assertEquals(LostFoundPost.STATUS_RETURNED, detail(vm).post.status)
        assertEquals(Claim.STATUS_APPROVED, detail(vm).claims.single().status)
        assertEquals(R.string.lf_claim_approved_message, vm.message.value?.getContentIfNotHandled())
        assertEquals(emptyList<Any>(), vm.matches.value) // returned posts show no suggestions

        // The claimant gets a "claim approved" message in the conversation about this post.
        val start = chats.claimApprovals.single()
        assertEquals(Chat.CONTEXT_LOST_FOUND, start.contextType)
        assertEquals("found", start.contextId)
        assertEquals("arif", start.requesterUid)
        assertEquals("Arif", start.requesterName)
        assertEquals("me", start.ownerUid)
    }

    @Test fun rejectingAClaim_postsNoChatMessage() {
        repository.posts["found"] = foundByOther.copy(ownerUid = "me", status = LostFoundPost.STATUS_CLAIM_PENDING)
        repository.claims["found"] = mutableMapOf("arif" to Claim(claimantUid = "arif", status = Claim.STATUS_PENDING))
        val vm = viewModel("found")
        vm.decideClaim("arif", approve = false)
        assertEquals(Claim.STATUS_REJECTED, detail(vm).claims.single().status)
        assertTrue(chats.claimApprovals.isEmpty())
    }

    @Test fun approvalStillSucceeds_whenTheChatMessageCannotBeSent() {
        repository.posts["found"] = foundByOther.copy(ownerUid = "me")
        repository.claims["found"] = mutableMapOf("arif" to Claim(claimantUid = "arif", status = Claim.STATUS_PENDING))
        chats.failWith = IOException("offline")
        val vm = viewModel("found")
        vm.decideClaim("arif", approve = true)
        assertEquals(Claim.STATUS_APPROVED, detail(vm).claims.single().status)
        assertEquals(R.string.lf_claim_approved_message, vm.message.value?.getContentIfNotHandled())
    }

    @Test fun othersCannotDecideOrDelete() {
        repository.claims["found"] = mutableMapOf(
            "arif" to Claim(claimantUid = "arif", status = Claim.STATUS_PENDING)
        )
        val vm = viewModel("found")
        vm.decideClaim("arif", approve = true)
        vm.delete()
        assertEquals(Claim.STATUS_PENDING, repository.claims.getValue("found").getValue("arif").status)
        assertNotNull(repository.posts["found"])
    }

    @Test fun matchesShowTheOppositeType() {
        val vm = viewModel("lost")
        val matches = vm.matches.value.orEmpty()
        assertEquals(listOf("found"), matches.map { it.item.id })
    }

    @Test fun ownerDeletes_screenCloses() {
        val vm = viewModel("lost")
        vm.delete()
        assertNull(repository.posts["lost"])
        assertNotNull(vm.closed.value)
    }

    @Test fun ownerMarksReturned() {
        val vm = viewModel("lost")
        vm.markReturned()
        assertEquals(LostFoundPost.STATUS_RETURNED, detail(vm).post.status)
        assertEquals(R.string.lf_marked_returned, vm.message.value?.getContentIfNotHandled())
    }

    @Test fun markReturned_turnsDownPendingClaims() {
        repository.posts["found"] = foundByOther.copy(ownerUid = "me", status = LostFoundPost.STATUS_CLAIM_PENDING)
        repository.claims["found"] = mutableMapOf(
            "arif" to Claim(claimantUid = "arif", status = Claim.STATUS_PENDING)
        )
        val vm = viewModel("found")
        vm.markReturned()
        assertEquals(LostFoundPost.STATUS_RETURNED, detail(vm).post.status)
        assertEquals(Claim.STATUS_REJECTED, detail(vm).claims.single().status)
    }

    @Test fun failedAction_keepsContentAndShowsMessage() {
        val vm = viewModel("found")
        repository.failWith = IOException("offline")
        vm.submitClaim("Nadia")
        assertTrue(vm.state.value is UiState.Success)
        assertEquals(R.string.error_generic, vm.message.value?.getContentIfNotHandled())
        assertEquals(false, vm.busy.value)
    }

    @Test fun claimsUnreadableOffline_stillShowsPostButNoClaimButton() {
        repository.failClaimReadsWith = IOException("offline, not cached")
        val vm = viewModel("found")
        val detail = detail(vm)
        assertEquals("Black wallet", detail.post.title)
        assertFalse(detail.claimsKnown)
        assertFalse(detail.canClaim)
    }

    @Test fun missingPost_showsNotFound() {
        val vm = viewModel("nope")
        assertEquals(UiState.Error(R.string.error_not_found), vm.state.value)
    }
}
