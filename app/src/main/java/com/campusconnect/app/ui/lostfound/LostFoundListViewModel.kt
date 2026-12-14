package com.campusconnect.app.ui.lostfound

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.LostFoundFilter
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.ui.common.PagedListLoader
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer

/**
 * Lost & Found list: Lost | Found, category and location filters, newest first, 20 per page.
 * The filters live in [SavedStateHandle] so they survive rotation and process death.
 */
class LostFoundListViewModel(
    private val repository: LostFoundRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    val type: String get() = savedState[KEY_TYPE] ?: LostFoundPost.TYPE_LOST
    val category: String? get() = savedState[KEY_CATEGORY]
    val location: String? get() = savedState[KEY_LOCATION]
    private val hasFilters get() = category != null || location != null

    private val loader = PagedListLoader(
        scope = viewModelScope,
        fetch = { cursor -> repository.getPosts(LostFoundFilter(type, category, location), cursor) },
        emptyState = {
            when {
                hasFilters -> UiState.Empty(R.string.empty_lost_found_filtered, filtered = true)
                type == LostFoundPost.TYPE_FOUND -> UiState.Empty(R.string.empty_found)
                else -> UiState.Empty(R.string.empty_lost)
            }
        }
    )
    val state = loader.state
    val footer = loader.footer
    val refreshing = loader.refreshing
    val message = loader.message

    private var seenVersion = ContentChanges.version(ContentChanges.Topic.LOST_FOUND)

    init {
        loader.reload()
    }

    fun setType(value: String) {
        if (value == type) return
        savedState[KEY_TYPE] = value
        loader.reload(reset = true)
    }

    fun setCategory(value: String?) {
        if (value == category) return
        savedState[KEY_CATEGORY] = value
        loader.reload(reset = true)
    }

    fun setLocation(value: String?) = setFilters(category, value)

    /** Category and place at once (from the filter sheet): one reload. */
    fun setFilters(category: String?, location: String?) {
        if (category == this.category && location == this.location) return
        savedState[KEY_CATEGORY] = category
        savedState[KEY_LOCATION] = location
        loader.reload(reset = true)
    }

    fun clearFilters() {
        savedState[KEY_CATEGORY] = null
        savedState[KEY_LOCATION] = null
        loader.reload(reset = true)
    }

    fun refresh() = loader.reload(userInitiated = true)

    fun retry() = loader.reload()

    fun loadMore() = loader.loadMore()

    /** Reloads when a post was created, edited or deleted since the list was loaded. */
    fun onScreenResumed() {
        val version = ContentChanges.version(ContentChanges.Topic.LOST_FOUND)
        if (version != seenVersion) {
            seenVersion = version
            loader.reload()
        }
    }

    companion object {
        private const val KEY_TYPE = "type"
        private const val KEY_CATEGORY = "category"
        private const val KEY_LOCATION = "location"

        val Factory = viewModelFactory {
            initializer { LostFoundListViewModel(appContainer().lostFoundRepository, createSavedStateHandle()) }
        }
    }
}
