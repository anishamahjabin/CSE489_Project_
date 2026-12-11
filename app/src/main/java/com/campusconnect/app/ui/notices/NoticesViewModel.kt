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
import com.campusconnect.app.util.OneShot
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
        else if (allNotices == null) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                allNotices = repository.getNotices()
                publish()
            } catch (e: Exception) {
                if (allNotices == null) {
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
        val all = allNotices ?: return // not loaded yet: keep Loading / Error
        val filtered = all.filter {
            SearchFilter.matchesCategory(category, it.category) &&
                SearchFilter.matchesQuery(query, it.title, it.body)
        }
        _state.value = when {
            all.isEmpty() -> UiState.Empty(R.string.empty_notices)
            filtered.isEmpty() -> UiState.Empty(R.string.empty_search_notices, filtered = true)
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
