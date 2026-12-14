package com.campusconnect.app.ui.events

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.CampusEvent
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.EventRepository
import com.campusconnect.app.data.repository.RegistrationResult
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.notifications.ReminderScheduler
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.launch

/**
 * Event detail logic: loads the event plus whether the current student is
 * registered, and registers / cancels through [EventRepository]'s transactions.
 *
 * The event id arrives as the "eventId" navigation argument.
 */
class EventDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val eventRepository: EventRepository,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val reminders: ReminderScheduler
) : ViewModel() {

    /** The three possible states of the Register button. */
    enum class ButtonState { REGISTER, REGISTERED, FULL }

    /** Everything the screen needs to draw itself. */
    data class Details(val event: CampusEvent, val isRegistered: Boolean) {
        val buttonState: ButtonState
            get() = when {
                isRegistered -> ButtonState.REGISTERED // can always cancel, even if full
                event.isFull -> ButtonState.FULL
                else -> ButtonState.REGISTER
            }
    }

    private val eventId: String = savedStateHandle["eventId"] ?: ""

    private val _state = MutableLiveData<UiState<Details>>()
    val state: LiveData<UiState<Details>> = _state

    /** True while a register/cancel transaction is running (disables the button). */
    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    /** One-time Snackbar messages. */
    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    /** The student's profile, needed for the registration document (loaded once). */
    private var currentUser: User? = null

    init {
        load()
    }

    /** Loads the event and the registration status. [showSpinner] = false for a quiet refresh. */
    fun load(showSpinner: Boolean = true) {
        if (showSpinner) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                val event = eventRepository.getEvent(eventId)
                if (event == null) {
                    _state.value = UiState.Error(R.string.error_not_found)
                    return@launch
                }
                val uid = authRepository.currentUserId
                val registered = uid != null && eventRepository.isRegistered(eventId, uid)
                _state.value = UiState.Success(Details(event, registered))
            } catch (e: Exception) {
                _state.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    /** Register if not registered; cancel if already registered. */
    fun onRegisterButtonClicked() {
        val details = (_state.value as? UiState.Success)?.data ?: return
        val uid = authRepository.currentUserId ?: return
        if (_busy.value == true) return

        _busy.value = true
        viewModelScope.launch {
            try {
                val result = if (details.isRegistered) {
                    eventRepository.unregister(eventId, uid)
                } else {
                    val user = currentUser ?: userRepository.getUser(uid)?.also { currentUser = it }
                    if (user == null) {
                        showMessage(R.string.error_profile_missing)
                        return@launch
                    }
                    eventRepository.register(eventId, user)
                }
                updateReminder(details.event, result)
                showMessage(messageFor(result))
                load(showSpinner = false) // refresh seats left + button state
            } catch (e: Exception) {
                // Transactions need the server, so offline shows a clear "you are offline" message.
                showMessage(ErrorMessages.forData(e))
            } finally {
                _busy.value = false
            }
        }
    }

    /** Registered: a reminder 1 hour before the start (skipped if that is past). Cancelled: none. */
    private fun updateReminder(event: CampusEvent, result: RegistrationResult) {
        when (result) {
            RegistrationResult.REGISTERED, RegistrationResult.ALREADY_REGISTERED -> {
                val start = event.startTime?.toDate()?.time ?: return
                reminders.schedule(event.id, event.title, start)
            }
            RegistrationResult.CANCELLED, RegistrationResult.NOT_REGISTERED -> reminders.cancel(event.id)
            RegistrationResult.EVENT_FULL -> Unit
        }
    }

    private fun messageFor(result: RegistrationResult): Int = when (result) {
        RegistrationResult.REGISTERED -> R.string.registration_success
        RegistrationResult.CANCELLED -> R.string.registration_cancelled
        RegistrationResult.EVENT_FULL -> R.string.registration_full
        RegistrationResult.ALREADY_REGISTERED -> R.string.registration_already
        RegistrationResult.NOT_REGISTERED -> R.string.registration_not_registered
    }

    private fun showMessage(resId: Int) {
        _message.value = OneShot(resId)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                EventDetailViewModel(
                    createSavedStateHandle(), c.eventRepository, c.authRepository, c.userRepository, c.reminderScheduler
                )
            }
        }
    }
}
