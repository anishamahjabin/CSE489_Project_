package com.campusconnect.app.ui.common

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The row under a paged list: nothing, a spinner while the next page loads, or Retry. */
enum class FooterState { HIDDEN, LOADING, ERROR }

/**
 * Loads a list 20 items at a time for a ViewModel (Lost & Found, Marketplace).
 *
 * [fetch] gets one page (cursor null = first page). [emptyState] decides the empty message,
 * e.g. "no matches" when filters are on. A new [reload] cancels a running load, so a fast
 * filter change never shows the results of the previous filter.
 * [messages] receives snackbar messages; a ViewModel can pass its own to share it with other actions.
 */
class PagedListLoader<T>(
    private val scope: CoroutineScope,
    private val fetch: suspend (cursor: Any?) -> Page<T>,
    private val emptyState: () -> UiState.Empty,
    private val messages: MutableLiveData<OneShot<Int>> = MutableLiveData()
) {
    private val _state = MutableLiveData<UiState<List<T>>>()
    val state: LiveData<UiState<List<T>>> = _state

    private val _footer = MutableLiveData(FooterState.HIDDEN)
    val footer: LiveData<FooterState> = _footer

    private val _refreshing = MutableLiveData(false)
    val refreshing: LiveData<Boolean> = _refreshing

    val message: LiveData<OneShot<Int>> = messages

    private var items: List<T>? = null
    private var cursor: Any? = null
    private var hasMore = false
    private var job: Job? = null

    /**
     * Loads the first page again.
     * - [reset] = the filters changed: forget the old list and show the skeleton.
     * - [userInitiated] = pull-to-refresh: show the refresh spinner, keep the list on failure.
     */
    fun reload(userInitiated: Boolean = false, reset: Boolean = false) {
        job?.cancel()
        if (reset) {
            items = null
            cursor = null
            hasMore = false
        }
        if (userInitiated) _refreshing.value = true else if (items == null) _state.value = UiState.Loading
        _footer.value = FooterState.HIDDEN
        job = scope.launch {
            try {
                val page = fetch(null)
                items = page.items
                cursor = page.nextCursor
                hasMore = page.hasMore
                publish()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (items == null) _state.value = UiState.Error(ErrorMessages.forData(e))
                else if (userInitiated) messages.value = OneShot(ErrorMessages.forData(e))
            } finally {
                if (userInitiated) _refreshing.value = false
            }
        }
    }

    /** Loads the next page, if there is one and nothing is loading. */
    fun loadMore() {
        if (!hasMore || items == null || job?.isActive == true) return
        _footer.value = FooterState.LOADING
        job = scope.launch {
            try {
                val page = fetch(cursor)
                items = items.orEmpty() + page.items
                cursor = page.nextCursor
                hasMore = page.hasMore
                _footer.value = FooterState.HIDDEN
                publish()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _footer.value = FooterState.ERROR
            }
        }
    }

    /** Changes the loaded items in place (e.g. removes an un-saved listing) without reloading. */
    fun edit(transform: (List<T>) -> List<T>) {
        items = items?.let(transform) ?: return
        publish()
    }

    private fun publish() {
        val list = items ?: return
        _state.value = if (list.isEmpty()) emptyState() else UiState.Success(list)
    }
}
