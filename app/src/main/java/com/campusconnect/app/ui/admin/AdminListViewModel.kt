package com.campusconnect.app.ui.admin

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.app.R
import com.campusconnect.app.data.model.Page
import com.campusconnect.app.ui.common.FooterState
import com.campusconnect.app.ui.common.PagedListLoader
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState

/**
 * Base for the admin list screens: 20 rows per page through [PagedListLoader].
 * Server-paged lists (reports, activity) pass the cursor on; short lists (notices, events,
 * users, attendees) load once and page the list in memory with [pageAt].
 * [topic] (optional) reloads the list when an editor changed that kind of content.
 */
abstract class AdminListViewModel<T>(private val topic: ContentChanges.Topic? = null) : ViewModel() {

    protected val messages = MutableLiveData<OneShot<Int>>()

    private val loader by lazy {
        PagedListLoader(viewModelScope, { cursor -> fetch(cursor) }, { emptyState() }, messages)
    }

    val state: LiveData<UiState<List<T>>> get() = loader.state
    val footer: LiveData<FooterState> get() = loader.footer
    val refreshing: LiveData<Boolean> get() = loader.refreshing
    val message: LiveData<OneShot<Int>> = messages

    private var started = false
    private var seenVersion = -1

    /** One page; [cursor] null = the first page. */
    protected abstract suspend fun fetch(cursor: Any?): Page<T>

    protected open fun emptyState(): UiState.Empty = UiState.Empty(R.string.admin_list_empty)

    /** Called before a pull-to-refresh, so in-memory lists download again. */
    protected open fun invalidate() = Unit

    /** First load (the screen calls it once; rotation keeps the list). */
    fun start() {
        if (started) return
        started = true
        seenVersion = topic?.let(ContentChanges::version) ?: -1
        loader.reload()
    }

    /** Back from an editor: reload only if that kind of content changed meanwhile. */
    fun reloadIfChanged() {
        val topic = topic ?: return
        val version = ContentChanges.version(topic)
        if (started && version != seenVersion) {
            seenVersion = version
            invalidate()
            loader.reload()
        }
    }

    fun refresh() {
        invalidate()
        loader.reload(userInitiated = true)
    }

    fun retry() = loader.reload()

    fun loadMore() = loader.loadMore()

    /** A filter or the search text changed. */
    protected fun restart() = loader.reload(reset = true)

    /** One page of an in-memory list; the cursor is the next position. */
    protected fun <E> List<E>.pageAt(cursor: Any?, size: Int = Page.DEFAULT_SIZE): Page<E> {
        val start = (cursor as? Int ?: 0).coerceIn(0, this.size)
        val end = minOf(start + size, this.size)
        return Page(subList(start, end), if (end < this.size) end else null)
    }
}
