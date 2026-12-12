package com.campusconnect.app.ui.market

import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.testutil.FakeAuthRepository
import com.campusconnect.app.testutil.FakeMarketplaceRepository
import com.campusconnect.app.testutil.MainDispatcherRule
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.UiState
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class MarketViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repository = FakeMarketplaceRepository()

    @Before fun setUp() {
        listOf(
            Listing(id = "book", category = "Books", condition = Listing.CONDITION_GOOD, priceBdt = 650),
            Listing(id = "lamp", category = "Electronics", condition = Listing.CONDITION_LIKE_NEW, priceBdt = 900),
            Listing(id = "calc", category = "Electronics", condition = Listing.CONDITION_LIKE_NEW, priceBdt = 1_800),
            Listing(id = "hoodie", category = "Clothing", priceBdt = 800, status = Listing.STATUS_RESERVED),
            Listing(id = "notes", category = "Books", priceBdt = 300, status = Listing.STATUS_SOLD)
        ).forEach { repository.listings[it.id] = it }
    }

    private fun viewModel(saved: SavedStateHandle = SavedStateHandle()) =
        MarketViewModel(repository, FakeAuthRepository(), saved)

    private fun ids(vm: MarketViewModel) = (vm.state.value as UiState.Success).data.map { it.id }

    @Test fun startsWithAvailableListingsOnly() {
        val vm = viewModel()
        assertEquals(listOf("book", "lamp", "calc"), ids(vm))
        assertEquals(ListingFilter(), repository.requestedFilters.single())
    }

    @Test fun categoryAndSort_areSentToTheRepository() {
        val vm = viewModel()
        vm.setCategory("Electronics")
        vm.setSort(ListingSort.PRICE_HIGH_LOW)
        assertEquals(listOf("calc", "lamp"), ids(vm))
        assertEquals(ListingFilter(category = "Electronics", sort = ListingSort.PRICE_HIGH_LOW), repository.requestedFilters.last())
    }

    @Test fun filterSheet_priceRangeAndUnavailable() {
        val vm = viewModel()
        vm.applyFilter(ListingFilter(maxPrice = 900, includeUnavailable = true))
        assertEquals(listOf("book", "lamp", "hoodie", "notes"), ids(vm))
        assertEquals(2, vm.filter.activeCount)
    }

    @Test fun sameFilterAgain_doesNotReload() {
        val vm = viewModel()
        vm.setCategory(null)
        assertEquals(1, repository.requestedFilters.size)
    }

    @Test fun noMatches_offersClearFiltersAndKeepsSort() {
        val vm = viewModel()
        vm.setSort(ListingSort.PRICE_LOW_HIGH)
        vm.setCategory("Furniture")
        assertEquals(UiState.Empty(R.string.empty_market_filtered, filtered = true), vm.state.value)

        vm.clearFilters()
        assertEquals(listOf("book", "lamp", "calc"), ids(vm))
        assertEquals(ListingSort.PRICE_LOW_HIGH, vm.filter.sort)
    }

    @Test fun emptyMarket_hasItsOwnMessage() {
        repository.listings.clear()
        assertEquals(UiState.Empty(R.string.empty_market), viewModel().state.value)
    }

    @Test fun loadError_showsError() {
        repository.failWith = IOException("offline")
        assertTrue(viewModel().state.value is UiState.Error)
    }

    @Test fun filterSurvivesProcessDeath() {
        val saved = SavedStateHandle()
        viewModel(saved).applyFilter(ListingFilter(category = "Books", minPrice = 500, sort = ListingSort.PRICE_HIGH_LOW))
        val restored = viewModel(SavedStateHandle(saved.keys().associateWith { saved.get<Any>(it) }))
        assertEquals(ListingFilter(category = "Books", minPrice = 500, sort = ListingSort.PRICE_HIGH_LOW), restored.filter)
        assertEquals(listOf("book"), ids(restored))
    }

    @Test fun heart_savesAtOnce() {
        val vm = viewModel()
        vm.toggleFavorite(repository.listings.getValue("lamp"))
        assertEquals(setOf("lamp"), vm.favorites.ids.value)
        assertEquals(setOf("lamp"), repository.favorites)
        assertEquals(R.string.listing_saved, vm.message.value?.getContentIfNotHandled())
    }

    @Test fun heart_flipsBackWhenTheSaveFails() {
        val vm = viewModel()
        repository.failFavoritesWith = IOException("offline")
        vm.toggleFavorite(repository.listings.getValue("lamp"))
        assertFalse(vm.favorites.isSaved("lamp"))
        assertTrue(repository.favorites.isEmpty())
    }

    @Test fun reloadsWhenAListingChangedElsewhere() {
        val vm = viewModel()
        vm.onScreenResumed()
        assertEquals(1, repository.requestedFilters.size)

        repository.listings["chair"] = Listing(id = "chair", category = "Furniture", priceBdt = 2_500)
        ContentChanges.bump(ContentChanges.Topic.LISTINGS)
        vm.onScreenResumed()
        assertEquals(listOf("book", "lamp", "calc", "chair"), ids(vm))
    }
}
