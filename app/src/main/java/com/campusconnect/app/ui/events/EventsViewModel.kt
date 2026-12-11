package com.campusconnect.app.ui.events

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.SearchFilter
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.launch

/**
 * Events tab logic: loads upcoming events (soonest first) and exposes the
 * *filtered* list as a [UiState] (Loading / Success / Empty / Error).
 *
 * Search (title and venue) and the selected category live in [SavedStateHandle],
 * so they survive rotation and process death. Filtering is done on the device.
 */
class EventsViewModel(
    private val repository: EventRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val _state = MutableLiveData<UiState<List<CampusEvent>>>()
    val state: LiveData<UiState<List<CampusEvent>>> = _state

    /** Everything loaded from Firestore; null until the first load succeeds. */
    private var allEvents: List<CampusEvent>? = null

    /** Current search text (matches title and venue). */
    val query: String get() = savedState[KEY_QUERY] ?: ""

    /** Selected category chip, or null for "All". */
    val category: String? get() = savedState[KEY_CATEGORY]

    private val _refreshing = MutableLiveData(false)
    /** True while a pull-to-refresh is running (drives the SwipeRefreshLayout spinner). */
    val refreshing: LiveData<Boolean> = _refreshing

    private val _message = MutableLiveData<OneShot<Int>>()
    /** One-off messages for a Snackbar, e.g. "you are offline" after a failed pull-to-refresh. */
    val message: LiveData<OneShot<Int>> = _message

    /**
     * Loads (or reloads) the list.
     *
     * - First load: shows the skeleton ([UiState.Loading]).
     * - Background reload (tab shown again): no spinner, the list just updates.
     * - [userInitiated] (pull-to-refresh): shows the refresh spinner; if it fails while a
     *   list is on screen, the list stays and a Snackbar explains why.
     */
    fun refresh(userInitiated: Boolean = false) {
        if (userInitiated) _refreshing.value = true
        else if (allEvents == null) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                allEvents = repository.getUpcomingEvents()
                publish()
            } catch (e: Exception) {
                if (allEvents == null) {
                    _state.value = UiState.Error(ErrorMessages.forData(e))
                } else if (userInitiated) {
                    _message.value = OneShot(ErrorMessages.forData(e))
                }
            } finally {
                if (userInitiated) _refreshing.value = false
            }
        }
    }

    fun setQuery(text: String) {
        if (text == query) return
        savedState[KEY_QUERY] = text
        publish()
    }

    fun setCategory(selected: String?) {
        if (selected == category) return
        savedState[KEY_CATEGORY] = selected
        publish()
    }

    /** Applies the search + category filter and posts the result. */
    private fun publish() {
        val all = allEvents ?: return // not loaded yet: keep Loading / Error
        val filtered = all.filter {
            SearchFilter.matchesCategory(category, it.category) &&
                SearchFilter.matchesQuery(query, it.title, it.venue)
        }
        _state.value = when {
            all.isEmpty() -> UiState.Empty(R.string.empty_events)
            filtered.isEmpty() -> UiState.Empty(R.string.empty_search_events, filtered = true)
            else -> UiState.Success(filtered)
        }
    }

    companion object {
        private const val KEY_QUERY = "query"
        private const val KEY_CATEGORY = "category"

        val Factory = viewModelFactory {
            initializer { EventsViewModel(appContainer().eventRepository, createSavedStateHandle()) }
        }
    }
}
