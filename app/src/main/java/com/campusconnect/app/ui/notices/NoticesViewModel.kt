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
import com.campusconnect.app.util.SearchFilter
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.launch

/**
 * Notices tab logic: loads the notices and exposes the *filtered* list as a
 * [UiState] (Loading / Success / Empty / Error).
 *
 * Search text and the selected category live in [SavedStateHandle], so they
 * survive rotation and the app being killed in the background.
 * Filtering happens on the device over the loaded list (see [SearchFilter]).
 */
class NoticesViewModel(
    private val repository: NoticeRepository,
    private val savedState: SavedStateHandle
) : ViewModel() {

    private val _state = MutableLiveData<UiState<List<Notice>>>()
    val state: LiveData<UiState<List<Notice>>> = _state

    /** Everything loaded from Firestore; null until the first load succeeds. */
    private var allNotices: List<Notice>? = null

    /** Current search text (matches title and body). */
    val query: String get() = savedState[KEY_QUERY] ?: ""

    /** Selected category chip, or null for "All". */
    val category: String? get() = savedState[KEY_CATEGORY]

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
                if (allNotices == null) {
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
        val all = allNotices ?: return // not loaded yet: keep Loading / Error
        val filtered = all.filter {
            SearchFilter.matchesCategory(category, it.category) &&
                SearchFilter.matchesQuery(query, it.title, it.body)
        }
        _state.value = when {
            all.isEmpty() -> UiState.Empty(R.string.empty_notices)
            filtered.isEmpty() -> UiState.Empty(R.string.empty_search_notices)
            else -> UiState.Success(filtered)
        }
    }

    companion object {
        private const val KEY_QUERY = "query"
        private const val KEY_CATEGORY = "category"

        val Factory = viewModelFactory {
            initializer { NoticesViewModel(appContainer().noticeRepository, createSavedStateHandle()) }
        }
    }
}
