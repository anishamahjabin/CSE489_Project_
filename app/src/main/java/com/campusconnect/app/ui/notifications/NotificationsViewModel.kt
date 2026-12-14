package com.campusconnect.app.ui.notifications

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.repository.NotificationRepository
import com.campusconnect.app.ui.common.FooterState
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Notification center: (a) notices posted since my last visit and (b) my notification items,
 * 20 per page, newest first. Opening the screen marks the announcements as seen (the bell
 * badge drops) but they stay listed as "new" during this visit.
 *
 * Changes (read, dismiss, mark all) are shown at once and then saved; a failed save reloads.
 */
class NotificationsViewModel(private val repository: NotificationRepository) : ViewModel() {

    private val _state = MutableLiveData<UiState<List<NotificationRow>>>()
    val state: LiveData<UiState<List<NotificationRow>>> = _state

    private val _footer = MutableLiveData(FooterState.HIDDEN)
    val footer: LiveData<FooterState> = _footer

    private val _refreshing = MutableLiveData(false)
    val refreshing: LiveData<Boolean> = _refreshing

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    private var announcements: List<NotificationRow.Announcement> = emptyList()
    private var items: List<AppNotification>? = null
    private var cursor: Any? = null
    private var job: Job? = null

    init {
        load()
    }

    fun load(userInitiated: Boolean = false) {
        job?.cancel()
        if (userInitiated) _refreshing.value = true else if (items == null) _state.value = UiState.Loading
        _footer.value = FooterState.HIDDEN
        job = viewModelScope.launch {
            try {
                val (news, page) = coroutineScope {
                    val news = async { repository.newAnnouncements() }
                    val page = async { repository.getPage(null) }
                    news.await() to page.await()
                }
                // Notices already listed this visit stay; newly posted ones are added on top.
                val known = announcements.associateBy { it.notice.id }
                announcements = news.map { known[it.id] ?: NotificationRow.Announcement(it, isNew = true) } +
                    announcements.filter { old -> news.none { it.id == old.notice.id } }
                items = page.items
                cursor = page.nextCursor
                publish()
                if (news.isNotEmpty()) quietly { repository.markAnnouncementsSeen() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (items == null) _state.value = UiState.Error(ErrorMessages.forData(e))
                else if (userInitiated) _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                if (userInitiated) _refreshing.value = false
            }
        }
    }

    /** Next 20 items (called near the end of the list). */
    fun loadMore() {
        val loaded = items ?: return
        val next = cursor ?: return
        if (job?.isActive == true) return
        _footer.value = FooterState.LOADING
        job = viewModelScope.launch {
            try {
                val page = repository.getPage(next)
                items = loaded + page.items.filter { new -> loaded.none { it.id == new.id } }
                cursor = page.nextCursor
                _footer.value = FooterState.HIDDEN
                publish()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _footer.value = FooterState.ERROR
            }
        }
    }

    /** Tapped an item: mark it read (the screen then opens its route). */
    fun onItemOpened(item: AppNotification) {
        if (item.read) return
        items = items?.map { if (it.id == item.id) it.copy(read = true) else it }
        publish()
        save { repository.markRead(item.id) }
    }

    fun onAnnouncementOpened(notice: Notice) {
        announcements = announcements.map { if (it.notice.id == notice.id) it.copy(isNew = false) else it }
        publish()
    }

    /** Swipe to dismiss (or the TalkBack "Dismiss" action). */
    fun dismiss(id: String) {
        items = items?.filterNot { it.id == id }
        publish()
        _message.value = OneShot(R.string.notification_dismissed)
        save { repository.delete(id) }
    }

    fun markAllRead() {
        val unread = items.orEmpty().any { !it.read } || announcements.any { it.isNew }
        if (!unread) {
            _message.value = OneShot(R.string.notifications_all_read_already)
            return
        }
        items = items?.map { it.copy(read = true) }
        announcements = announcements.map { it.copy(isNew = false) }
        publish()
        save { repository.markAllRead() }
    }

    private fun publish() {
        val list = items ?: return
        val rows = buildRows(announcements, list)
        _state.value = if (rows.isEmpty()) UiState.Empty(R.string.notifications_empty) else UiState.Success(rows)
    }

    /** Saves in the background; on failure shows the error and reloads the real state. */
    private fun save(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
                load()
            }
        }
    }

    private suspend fun quietly(action: suspend () -> Unit) {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Seen-marker not saved (offline): the badge counts these notices once more. Harmless.
        }
    }

    companion object {
        /** Announcements first (with a header), then my items (with a header when both exist). */
        fun buildRows(
            announcements: List<NotificationRow.Announcement>,
            items: List<AppNotification>
        ): List<NotificationRow> = buildList {
            if (announcements.isNotEmpty()) {
                add(NotificationRow.Header(R.string.notifications_section_announcements))
                addAll(announcements)
            }
            if (items.isNotEmpty()) {
                if (announcements.isNotEmpty()) add(NotificationRow.Header(R.string.notifications_section_activity))
                items.forEach { add(NotificationRow.Item(it)) }
            }
        }

        val Factory = viewModelFactory {
            initializer { NotificationsViewModel(appContainer().notificationRepository) }
        }
    }
}
