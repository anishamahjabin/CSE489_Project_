package com.campusconnect.app.notifications

import android.util.Log
import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.repository.NotificationRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * The ONE app-wide listener: my unread notification items created after this session
 * started (at most 20). Started after login / on app start, stopped on logout.
 *
 * For each new item:
 * - about the chat on screen: nothing;
 * - app in the foreground: an in-app banner ([banners], shown by MainActivity);
 * - app in the background (process alive): a system notification, if the preferences allow it.
 * [changes] ticks on every new item so the bell badge can refresh.
 */
class NotificationWatcher(
    private val repository: NotificationRepository,
    private val notifier: SystemNotifier,
    private val foreground: ForegroundTracker,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val _banners = MutableSharedFlow<AppNotification>(extraBufferCapacity = BUFFER)
    val banners: SharedFlow<AppNotification> = _banners

    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes

    /** Updated by Notification settings, so a switch works at once. */
    @Volatile
    var prefs = NotificationPrefs()

    private var job: Job? = null
    /** Ids already handled, so an item is announced once even if a snapshot repeats it. */
    private val handled = LinkedHashSet<String>()

    val isRunning: Boolean get() = job?.isActive == true

    fun start(prefs: NotificationPrefs) {
        this.prefs = prefs
        if (isRunning) return
        val since = clock()
        job = scope.launch {
            repository.newItems(since)
                .catch { Log.w(TAG, "Notification listener stopped (${it.javaClass.simpleName})") }
                .collect { items -> handle(items) }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        handled.clear()
    }

    private fun handle(items: List<AppNotification>) {
        val fresh = items.filter { handled.add(it.id) }.asReversed() // oldest first
        if (fresh.isEmpty()) return
        while (handled.size > MAX_REMEMBERED) handled.remove(handled.first())
        _changes.value++
        for (item in fresh) {
            if (NotificationFormatter.isForOpenChat(item, ChatPresence.openChatId)) continue
            if (foreground.isForeground) {
                _banners.tryEmit(item)
            } else if (NotificationFormatter.isAllowed(item, prefs)) {
                notifier.show(item)
            }
        }
    }

    private companion object {
        const val TAG = "NotificationWatcher"
        const val BUFFER = 8
        const val MAX_REMEMBERED = 200
    }
}
