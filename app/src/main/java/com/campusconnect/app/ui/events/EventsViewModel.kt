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

    /**
     * Loads (or reloads) the events. The spinner is shown only when nothing is on
     * screen yet; e.g. after returning from a detail screen the list just updates.
     */
    fun refresh() {
        if (_state.value !is UiState.Success) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                allEvents = repository.getUpcomingEvents()
                publish()
            } catch (e: Exception) {
                if (allEvents == null) {
                    _state.value = UiState.Error(ErrorMessages.forData(e))
                }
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
            filtered.isEmpty() -> UiState.Empty(R.string.empty_search_events)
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
