package com.campusconnect.app.ui.events

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.launch

/**
 * Events tab logic: loads upcoming events (soonest first) and exposes them as a
 * [UiState] (Loading / Success / Empty / Error).
 */
class EventsViewModel(private val repository: EventRepository) : ViewModel() {

    private val _state = MutableLiveData<UiState<List<CampusEvent>>>()
    val state: LiveData<UiState<List<CampusEvent>>> = _state

    /** Everything loaded from Firestore. */
    private var allEvents: List<CampusEvent> = emptyList()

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
                if (_state.value !is UiState.Success) {
                    _state.value = UiState.Error(ErrorMessages.forData(e))
                }
            }
        }
    }

    private fun publish() {
        _state.value = if (allEvents.isEmpty()) {
            UiState.Empty(R.string.empty_events)
        } else {
            UiState.Success(allEvents)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { EventsViewModel(appContainer().eventRepository) }
        }
    }
}
