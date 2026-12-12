package com.campusconnect.app.ui.market

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.ListingFilter
import com.campusconnect.app.data.model.ListingSort
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.ui.common.PagedListLoader
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/**
 * Market tab: listings in a grid, filtered and sorted on the server, 20 per page, with hearts.
 * The filter lives in [SavedStateHandle] so it survives rotation and process death.
 */
class MarketViewModel(
    private val repository: MarketplaceRepository,
    authRepository: AuthRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    val myUid: String? = authRepository.currentUserId

    val filter: ListingFilter get() = MarketUi.loadFilter(savedState)

    private val _message = MutableLiveData<OneShot<Int>>()

    private val loader = PagedListLoader(
        scope = viewModelScope,
        fetch = { cursor -> repository.getListings(filter, cursor) },
        emptyState = {
            if (filter.activeCount > 0) UiState.Empty(R.string.empty_market_filtered, filtered = true)
            else UiState.Empty(R.string.empty_market)
        },
        messages = _message
    )
    val state = loader.state
    val footer = loader.footer
    val refreshing = loader.refreshing
    val message = loader.message

    val favorites = Favorites(viewModelScope, repository, _message)

    private var seenVersion = ContentChanges.version(ContentChanges.Topic.LISTINGS)

    init {
        loader.reload()
        favorites.refreshIfChanged()
    }

    /** Applies a whole filter (from the filter sheet). */
    fun applyFilter(value: ListingFilter) {
        if (value == filter) return
        MarketUi.saveFilter(savedState, value)
        loader.reload(reset = true)
    }

    fun setCategory(value: String?) = applyFilter(filter.copy(category = value))

    fun setSort(value: ListingSort) = applyFilter(filter.copy(sort = value))

    fun clearFilters() = applyFilter(filter.cleared())

    fun toggleFavorite(listing: Listing) = favorites.toggle(listing.id)

    fun refresh() = loader.reload(userInitiated = true)

    fun retry() = loader.reload()

    fun loadMore() = loader.loadMore()

    /** Reloads when a listing was created, edited, sold or deleted since the list was loaded. */
    fun onScreenResumed() {
        favorites.refreshIfChanged()
        val version = ContentChanges.version(ContentChanges.Topic.LISTINGS)
        if (version != seenVersion) {
            seenVersion = version
            loader.reload()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                MarketViewModel(container.marketplaceRepository, container.authRepository, createSavedStateHandle())
            }
        }
    }
}
