package com.campusconnect.app.ui.notifications

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.data.model.NotificationPrefs
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.notifications.NotificationKind
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * The four notification switches (users/{uid}.notificationPrefs). A change is applied at once
 * ([applyPrefs]: the listener and the announcements topic) and then saved.
 */
class NotificationSettingsViewModel(
    private val auth: AuthRepository,
    private val users: UserRepository,
    private val applyPrefs: (NotificationPrefs) -> Unit
) : ViewModel() {

    private val _prefs = MutableLiveData<UiState<NotificationPrefs>>()
    val prefs: LiveData<UiState<NotificationPrefs>> = _prefs

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    init {
        load()
    }

    fun load() {
        val uid = auth.currentUserId ?: return
        _prefs.value = UiState.Loading
        viewModelScope.launch {
            _prefs.value = try {
                UiState.Success(users.getNotificationPrefs(uid))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    fun set(kind: NotificationKind, on: Boolean) {
        val uid = auth.currentUserId ?: return
        val current = (_prefs.value as? UiState.Success)?.data ?: return
        val updated = when (kind) {
            NotificationKind.MESSAGES -> current.copy(messages = on)
            NotificationKind.EVENTS -> current.copy(events = on)
            NotificationKind.ANNOUNCEMENTS -> current.copy(announcements = on)
            NotificationKind.LOST_FOUND -> current.copy(lostFound = on)
        }
        if (updated == current) return
        _prefs.value = UiState.Success(updated)
        applyPrefs(updated)
        viewModelScope.launch {
            try {
                users.setNotificationPrefs(uid, updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
                _prefs.value = UiState.Success(current)
                applyPrefs(current)
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                NotificationSettingsViewModel(c.authRepository, c.userRepository, c::applyNotificationPrefs)
            }
        }
    }
}
