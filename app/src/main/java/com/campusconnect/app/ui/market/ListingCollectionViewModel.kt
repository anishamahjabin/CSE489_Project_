package com.campusconnect.app.ui.market

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.PagedListLoader
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/**
 * "My listings" (everything I sell, sold ones too) or "Saved" (my hearts), 20 per page.
 * The mode comes from the navigation argument [Router.ARG_COLLECTION].
 */
class ListingCollectionViewModel(
    savedState: SavedStateHandle,
    private val repository: MarketplaceRepository,
    authRepository: AuthRepository
) : ViewModel() {

    val isSaved: Boolean = savedState.get<String>(Router.ARG_COLLECTION) == Router.COLLECTION_SAVED
    val myUid: String? = authRepository.currentUserId

    private val _message = MutableLiveData<OneShot<Int>>()

    private val loader = PagedListLoader(
        scope = viewModelScope,
        fetch = { cursor ->
            if (isSaved) repository.getFavoriteListings(cursor)
            else repository.getListingsBySeller(myUid.orEmpty(), activeOnly = false, cursor = cursor)
        },
        emptyState = { UiState.Empty(if (isSaved) R.string.empty_saved else R.string.empty_my_listings) },
        messages = _message
    )
    val state = loader.state
    val footer = loader.footer
    val refreshing = loader.refreshing
    val message = loader.message

    val favorites = Favorites(viewModelScope, repository, _message)

    private val _removed = MutableLiveData<OneShot<Listing>>()
    /** Saved screen: fires after a heart was removed, so the screen can offer Undo. */
    val removed: LiveData<OneShot<Listing>> = _removed

    private val topic = if (isSaved) ContentChanges.Topic.FAVORITES else ContentChanges.Topic.LISTINGS
    private var seenVersion = ContentChanges.version(topic)

    init {
        loader.reload()
        if (isSaved) favorites.refreshIfChanged()
    }

    /** Saved screen: un-saving removes the card. */
    fun unsave(listing: Listing) {
        favorites.set(listing.id, save = false, quiet = true) {
            loader.edit { list -> list.filterNot { it.id == listing.id } }
            seenVersion = ContentChanges.version(topic)
            _removed.value = OneShot(listing)
        }
    }

    /** Undo of [unsave]: saves it again and reloads, so it returns to its place. */
    fun undoUnsave(listing: Listing) {
        favorites.set(listing.id, save = true, quiet = true) {
            seenVersion = ContentChanges.version(topic)
            loader.reload()
        }
    }

    fun refresh() = loader.reload(userInitiated = true)

    fun retry() = loader.reload()

    fun loadMore() = loader.loadMore()

    fun onScreenResumed() {
        if (isSaved) favorites.refreshIfChanged()
        val version = ContentChanges.version(topic)
        if (version != seenVersion) {
            seenVersion = version
            loader.reload()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ListingCollectionViewModel(createSavedStateHandle(), container.marketplaceRepository, container.authRepository)
            }
        }
    }
}
