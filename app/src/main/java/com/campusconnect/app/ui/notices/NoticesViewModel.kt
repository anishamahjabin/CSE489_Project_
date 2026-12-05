package com.campusconnect.app.ui.notices

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.launch

/**
 * Notices tab logic: loads the notices and exposes them as a [UiState]
 * (Loading / Success / Empty / Error).
 */
class NoticesViewModel(private val repository: NoticeRepository) : ViewModel() {

    private val _state = MutableLiveData<UiState<List<Notice>>>()
    val state: LiveData<UiState<List<Notice>>> = _state

    /** Everything loaded from Firestore. */
    private var allNotices: List<Notice> = emptyList()

    /**
     * Loads (or reloads) the notices.
     * The spinner is shown only when there is nothing on screen yet, so a
     * background refresh does not make the list flicker.
     */
    fun refresh() {
        if (_state.value !is UiState.Success) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                allNotices = repository.getNotices()
                publish()
            } catch (e: Exception) {
                // Keep showing the old list if we have one; otherwise show the error.
                if (_state.value !is UiState.Success) {
                    _state.value = UiState.Error(ErrorMessages.forData(e))
                }
            }
        }
    }

    private fun publish() {
        _state.value = if (allNotices.isEmpty()) {
            UiState.Empty(R.string.empty_notices)
        } else {
            UiState.Success(allNotices)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { NoticesViewModel(appContainer().noticeRepository) }
        }
    }
}
