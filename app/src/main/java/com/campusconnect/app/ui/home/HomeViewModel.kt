package com.campusconnect.app.ui.home

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.model.Notice
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.NoticeRepository
import com.campusconnect.app.data.repository.NotificationRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.notifications.NotificationFormatter
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * Home dashboard logic: the signed-in user (for the greeting) and the carousels.
 * All carousels are loaded in parallel and only a few documents each (limit queries).
 * Notices and events decide success or error; the Marketplace and Lost & Found rows are
 * extras that are simply left empty if they cannot be loaded.
 */
class HomeViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val noticeRepository: NoticeRepository,
    private val eventRepository: EventRepository,
    private val marketplaceRepository: MarketplaceRepository,
    private val lostFoundRepository: LostFoundRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    data class HomeData(
        val pinnedNotices: List<Notice>,
        val upcomingEvents: List<CampusEvent>,
        val latestListings: List<Listing> = emptyList(),
        val recentLostFound: List<LostFoundPost> = emptyList()
    )

    private val _state = MutableLiveData<UiState<HomeData>>()
    val state: LiveData<UiState<HomeData>> = _state

    private val _user = MutableLiveData<User?>()
    /** The signed-in user's profile, or null until loaded (the greeting then has no name). */
    val user: LiveData<User?> = _user

    private val _refreshing = MutableLiveData(false)
    val refreshing: LiveData<Boolean> = _refreshing

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    private var data: HomeData? = null

    private val _badge = MutableLiveData<String?>(null)
    /** Bell badge text: unread items + new notices ("99+" above 99; null = no badge). */
    val badge: LiveData<String?> = _badge

    /** Two count queries (no documents are downloaded). A failure keeps the old badge. */
    fun refreshBadge() {
        viewModelScope.launch {
            try {
                val count = coroutineScope {
                    val unread = async { notificationRepository.unreadCount() }
                    val news = async { notificationRepository.newAnnouncementCount() }
                    unread.await() + news.await()
                }
                _badge.value = NotificationFormatter.badgeText(count)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline: keep the last badge.
            }
        }
    }

    /** Same rules as the list screens: skeleton on first load, spinner only for pull-to-refresh. */
    fun refresh(userInitiated: Boolean = false) {
        if (userInitiated) _refreshing.value = true
        else if (data == null) _state.value = UiState.Loading
        loadUser()
        viewModelScope.launch {
            try {
                val loaded = coroutineScope {
                    val notices = async { noticeRepository.getPinnedNotices(CAROUSEL_SIZE) }
                    val events = async { eventRepository.getNextEvents(CAROUSEL_SIZE) }
                    val listings = async { orEmpty { marketplaceRepository.getLatestListings(CAROUSEL_SIZE.toInt()) } }
                    val lostFound = async { orEmpty { lostFoundRepository.getRecentPosts(CAROUSEL_SIZE.toInt()) } }
                    HomeData(notices.await(), events.await(), listings.await(), lostFound.await())
                }
                data = loaded
                _state.value = UiState.Success(loaded)
            } catch (e: Exception) {
                if (data == null) {
                    _state.value = UiState.Error(ErrorMessages.forData(e))
                } else if (userInitiated) {
                    _message.value = OneShot(ErrorMessages.forData(e))
                }
            } finally {
                if (userInitiated) _refreshing.value = false
            }
        }
    }

    /** An optional row: empty instead of failing the whole screen. */
    private suspend fun <T> orEmpty(block: suspend () -> List<T>): List<T> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }

    /** Reloaded each time, so a name changed on the Profile tab shows up here too. */
    private fun loadUser() {
        val uid = authRepository.currentUserId ?: return
        viewModelScope.launch {
            try {
                userRepository.getUser(uid)?.let { _user.value = it }
            } catch (_: Exception) {
                // Keep the previous greeting; the carousels report connection problems.
            }
        }
    }

    companion object {
        /** Cards per Home carousel. */
        const val CAROUSEL_SIZE = 5L

        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                HomeViewModel(
                    c.authRepository, c.userRepository, c.noticeRepository, c.eventRepository,
                    c.marketplaceRepository, c.lostFoundRepository, c.notificationRepository
                )
            }
        }
    }
}
