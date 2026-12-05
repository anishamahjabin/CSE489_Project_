package com.campusconnect.app.ui.notices

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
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
 * Loads one notice for the detail screen.
 * The notice id arrives as the "noticeId" navigation argument (read via [SavedStateHandle]).
 */
class NoticeDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: NoticeRepository
) : ViewModel() {

    private val noticeId: String = savedStateHandle["noticeId"] ?: ""

    private val _state = MutableLiveData<UiState<Notice>>()
    val state: LiveData<UiState<Notice>> = _state

    init {
        load()
    }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            _state.value = try {
                repository.getNotice(noticeId)?.let { UiState.Success(it) }
                    ?: UiState.Error(R.string.error_not_found)
            } catch (e: Exception) {
                UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                NoticeDetailViewModel(createSavedStateHandle(), appContainer().noticeRepository)
            }
        }
    }
}
