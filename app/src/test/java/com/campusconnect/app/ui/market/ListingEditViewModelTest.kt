package com.campusconnect.app.ui.market

import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingDraft
import com.campusconnect.app.testutil.FakeAuthRepository
import com.campusconnect.app.testutil.FakeMarketplaceRepository
import com.campusconnect.app.testutil.FakeUserRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.EmailVerification
import com.campusconnect.app.ui.market.ListingEditViewModel.Field
import com.campusconnect.app.util.FieldError
import com.campusconnect.app.util.PostingPolicy
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.image.ImagePreparer
import com.campusconnect.app.util.image.PreparedImages
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ListingEditViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repository = FakeMarketplaceRepository()
    private val imagePreparer = mockk<ImagePreparer> {
        coEvery { prepare(any(), any()) } returns PreparedImages.NONE
    }

    private fun viewModel(args: Map<String, Any?> = emptyMap(), requireVerifiedEmail: Boolean = false): ListingEditViewModel {
        val auth = FakeAuthRepository(isEmailVerified = false)
        return ListingEditViewModel(
            SavedStateHandle(args), repository, imagePreparer,
            EmailVerification(PostingPolicy(auth, requireVerifiedEmail), auth, FakeUserRepository())
        )
    }

    private fun ListingEditViewModel.fillChoices() {
        setCondition(Listing.CONDITION_GOOD)
        setCategory("Stationery")
        setMeetupSpot("Cafeteria", true)
        setMeetupSpot("Library", true)
    }

    @Test fun emptyForm_showsEveryError() {
        val vm = viewModel()
        vm.showPreview(title = "", description = "short", priceText = "")
        val errors = vm.errors.value.orEmpty()
        assertEquals(FieldError.Required, errors[Field.TITLE])
        assertEquals(FieldError.TooShort(10), errors[Field.DESCRIPTION])
        assertEquals(FieldError.Required, errors[Field.PRICE])
        assertEquals(FieldError.Required, errors[Field.CONDITION])
        assertEquals(FieldError.Required, errors[Field.CATEGORY])
        assertEquals(FieldError.Required, errors[Field.MEETUP])
        assertNull(vm.preview.value)
    }

    @Test fun invalidPrice_blocksThePreview() {
        val vm = viewModel()
        vm.fillChoices()
        vm.showPreview("Desk organizer", "Wooden, four slots.", "12.5")
        assertEquals(mapOf(Field.PRICE to FieldError.InvalidPrice), vm.errors.value)
        assertNull(vm.preview.value)
    }

    @Test fun validForm_previewsTheTrimmedDraft() {
        val vm = viewModel()
        vm.fillChoices()
        vm.setNegotiable(true)
        vm.showPreview("  Desk organizer ", "Wooden, four slots.", "1,200")
        val draft = vm.preview.value?.getContentIfNotHandled()
        assertEquals(
            ListingDraft(
                title = "Desk organizer", description = "Wooden, four slots.", priceBdt = 1_200, negotiable = true,
                condition = Listing.CONDITION_GOOD, category = "Stationery",
                // Campus order, not tapping order.
                meetupSpots = listOf("Library", "Cafeteria")
            ),
            draft
        )
        assertNull(repository.created)
    }

    @Test fun choosingAValue_clearsItsError() {
        val vm = viewModel()
        vm.showPreview("", "", "")
        vm.setCategory("Books")
        assertFalse(Field.CATEGORY in vm.errors.value.orEmpty())
    }

    @Test fun post_createsTheListing() {
        val vm = viewModel()
        vm.fillChoices()
        vm.save("Desk organizer", "Wooden, four slots.", "0")
        assertEquals(0L, repository.created?.first?.priceBdt)
        assertEquals(ListingEditViewModel.Saved("new-1", offline = false), vm.saved.value?.getContentIfNotHandled())
        coVerify { imagePreparer.prepare(emptyList(), emptyList()) }
    }

    @Test fun postWhileOffline_isQueued() {
        repository.confirmSaves = false
        val vm = viewModel()
        vm.fillChoices()
        vm.save("Desk organizer", "Wooden, four slots.", "300")
        assertTrue(vm.saved.value!!.getContentIfNotHandled()!!.offline)
    }

    @Test fun saveError_keepsTheFormAndShowsAMessage() {
        repository.failWith = IOException("offline")
        val vm = viewModel()
        vm.fillChoices()
        vm.save("Desk organizer", "Wooden, four slots.", "300")
        assertNull(vm.saved.value)
        assertFalse(vm.saving.value!!)
        assertTrue(vm.message.value != null)
    }

    @Test fun unverifiedEmail_cannotPostWhenRequired() {
        val vm = viewModel(requireVerifiedEmail = true)
        vm.fillChoices()
        vm.showPreview("Desk organizer", "Wooden, four slots.", "300")
        assertEquals(R.string.verify_email_needed, vm.message.value?.getContentIfNotHandled())
        assertNull(vm.preview.value)
    }

    @Test fun edit_prefillsOnceAndKeepsPhotosWhenUnchanged() {
        repository.listings["lamp"] = Listing(
            id = "lamp", title = "LED lamp", sellerUid = "me", condition = Listing.CONDITION_LIKE_NEW,
            category = "Electronics", meetupSpots = listOf("Library"), negotiable = true, priceBdt = 900
        )
        val vm = viewModel(mapOf(Router.ARG_LISTING_ID to "lamp"))
        assertEquals(UiState.Success(Unit), vm.loadState.value)
        assertEquals("LED lamp", vm.prefill.value?.getContentIfNotHandled()?.title)
        assertEquals(Listing.CONDITION_LIKE_NEW, vm.condition)
        assertTrue(vm.negotiable)

        vm.save("LED desk lamp", "Bright, with a USB port.", "850")
        val (id, draft, images) = repository.updated!!
        assertEquals("lamp", id)
        assertEquals(850L, draft.priceBdt)
        assertNull(images) // photos untouched
    }

    @Test fun soldListing_cannotBeEdited() {
        repository.listings["notes"] = Listing(id = "notes", sellerUid = "me", status = Listing.STATUS_SOLD)
        val vm = viewModel(mapOf(Router.ARG_LISTING_ID to "notes"))
        assertEquals(UiState.Error(R.string.error_not_found), vm.loadState.value)
    }
}
