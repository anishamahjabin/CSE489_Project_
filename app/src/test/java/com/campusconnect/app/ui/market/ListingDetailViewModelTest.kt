package com.campusconnect.app.ui.market

import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.ChatPartner
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.testutil.FakeAuthRepository
import com.campusconnect.app.testutil.FakeMarketplaceRepository
import com.campusconnect.app.testutil.FakeUserRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.UiState
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ListingDetailViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repository = FakeMarketplaceRepository(currentUid = "me")
    private val users = FakeUserRepository().apply {
        publicProfiles["arif"] = PublicProfile(uid = "arif", name = "Arif Hossain")
        publicProfiles["me"] = PublicProfile(uid = "me", name = "Nadia Rahman")
    }

    private fun viewModel(id: String, uid: String = "me") =
        ListingDetailViewModel(SavedStateHandle(mapOf(Router.ARG_LISTING_ID to id)), repository, users, FakeAuthRepository(uid))

    private fun detail(vm: ListingDetailViewModel) = (vm.state.value as UiState.Success).data

    private fun add(listing: Listing) {
        repository.listings[listing.id] = listing
    }

    @Test fun buyerView_showsSellerAndHeart() {
        add(Listing(id = "lamp", sellerUid = "arif"))
        val vm = viewModel("lamp")
        assertFalse(detail(vm).isSeller)
        assertFalse(detail(vm).canRate)
        assertEquals("Arif Hossain", vm.seller.value?.name)

        vm.toggleFavorite()
        assertEquals(setOf("lamp"), repository.favorites)
    }

    @Test fun missingListing_isNotFound() {
        assertEquals(UiState.Error(R.string.error_not_found), viewModel("gone").state.value)
    }

    @Test fun seller_cannotSaveOwnListing() {
        add(Listing(id = "chair", sellerUid = "me"))
        val vm = viewModel("chair")
        assertTrue(detail(vm).isSeller)
        vm.toggleFavorite()
        assertTrue(repository.favorites.isEmpty())
    }

    @Test fun seller_reservesAndUnreserves() {
        add(Listing(id = "chair", sellerUid = "me"))
        val vm = viewModel("chair")
        vm.setReserved(true)
        assertTrue(detail(vm).listing.isReserved)
        assertEquals(R.string.listing_marked_reserved, vm.message.value?.getContentIfNotHandled())
        vm.setReserved(false)
        assertEquals(Listing.STATUS_AVAILABLE, detail(vm).listing.status)
    }

    @Test fun otherUsers_cannotChangeTheListing() {
        add(Listing(id = "lamp", sellerUid = "arif"))
        val vm = viewModel("lamp")
        vm.setReserved(true)
        vm.markSold(ChatPartner("me", "Nadia"))
        vm.delete()
        assertEquals(Listing.STATUS_AVAILABLE, repository.listings.getValue("lamp").status)
    }

    @Test fun markSold_offersThePeopleWhoChatted() {
        add(Listing(id = "chair", sellerUid = "me"))
        repository.chatPartners["chair"] = listOf(ChatPartner("arif", "Arif Hossain"))
        val vm = viewModel("chair")
        vm.startMarkSold()
        assertEquals(listOf(ChatPartner("arif", "Arif Hossain")), vm.buyerChoices.value?.getContentIfNotHandled())

        vm.markSold(ChatPartner("arif", "Arif Hossain"))
        assertTrue(detail(vm).listing.isSold)
        assertEquals("arif", repository.listings.getValue("chair").soldToUid)
    }

    @Test fun markSold_offline_stillOffersSomeoneElse() {
        add(Listing(id = "chair", sellerUid = "me"))
        val vm = viewModel("chair")
        repository.failWith = IOException("offline")
        vm.startMarkSold()
        assertEquals(emptyList<ChatPartner>(), vm.buyerChoices.value?.getContentIfNotHandled())
        assertFalse(vm.busy.value!!)
    }

    @Test fun soldIsFinal() {
        add(Listing(id = "chair", sellerUid = "me", status = Listing.STATUS_SOLD))
        val vm = viewModel("chair")
        vm.setReserved(true)
        vm.startMarkSold()
        assertEquals(Listing.STATUS_SOLD, repository.listings.getValue("chair").status)
        assertNull(vm.buyerChoices.value)
    }

    @Test fun buyer_ratesOnceAndTheSellerCardUpdates() {
        add(Listing(id = "notes", sellerUid = "arif", status = Listing.STATUS_SOLD, soldToUid = "me"))
        repository.onRated = { seller, stars ->
            users.publicProfiles[seller] = users.publicProfiles.getValue(seller).let {
                it.copy(ratingSum = it.ratingSum + stars, ratingCount = it.ratingCount + 1)
            }
        }
        val vm = viewModel("notes")
        assertTrue(detail(vm).isBuyer)
        assertTrue(detail(vm).canRate)

        vm.rateSeller(4, "Neat notes")
        assertEquals(4, detail(vm).myRating?.stars)
        assertFalse(detail(vm).canRate)
        assertEquals(1L, vm.seller.value?.ratingCount)
        assertEquals(R.string.rating_sent, vm.message.value?.getContentIfNotHandled())

        vm.rateSeller(1, "again") // ignored: already rated
        assertEquals(4, repository.ratings.getValue("arif").values.single().stars)
    }

    @Test fun invalidStars_areIgnored() {
        add(Listing(id = "notes", sellerUid = "arif", status = Listing.STATUS_SOLD, soldToUid = "me"))
        val vm = viewModel("notes")
        vm.rateSeller(0, "")
        vm.rateSeller(6, "")
        vm.rateSeller(5, "x".repeat(301))
        assertTrue(repository.ratings.isEmpty())
    }

    @Test fun onlyTheChosenBuyerMayRate() {
        add(Listing(id = "notes", sellerUid = "arif", status = Listing.STATUS_SOLD, soldToUid = "someone"))
        val vm = viewModel("notes")
        assertFalse(detail(vm).isBuyer)
        vm.rateSeller(5, "")
        assertTrue(repository.ratings.isEmpty())
    }

    @Test fun ratingCheckFailedOffline_doesNotOfferRate() {
        add(Listing(id = "notes", sellerUid = "arif", status = Listing.STATUS_SOLD, soldToUid = "me"))
        repository.failRatingReadsWith = IOException("offline")
        val vm = viewModel("notes")
        assertTrue(detail(vm).isBuyer)
        assertFalse(detail(vm).ratingKnown)
        assertFalse(detail(vm).canRate)
    }

    @Test fun delete_closesTheScreen() {
        add(Listing(id = "chair", sellerUid = "me"))
        val vm = viewModel("chair")
        vm.delete()
        assertTrue(repository.listings.isEmpty())
        assertTrue(vm.closed.value != null)
    }
}
