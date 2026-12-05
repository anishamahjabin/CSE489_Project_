package com.campusconnect.app.ui.auth

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.ValidationError
import com.campusconnect.app.util.Validators
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.launch

/**
 * Login screen logic.
 *
 * - [fieldErrors]: the validation error for each field (null = valid).
 * - [state]: null while idle, then Loading -> Success / Error.
 *
 * Both survive rotation because the ViewModel outlives the Fragment's view.
 * Users with unverified emails may still log in (the Profile tab shows a reminder banner).
 */
class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {

    data class FieldErrors(
        val email: ValidationError? = null,
        val password: ValidationError? = null
    ) {
        val hasErrors get() = email != null || password != null
    }

    private val _fieldErrors = MutableLiveData(FieldErrors())
    val fieldErrors: LiveData<FieldErrors> = _fieldErrors

    private val _state = MutableLiveData<UiState<Unit>?>(null)
    val state: LiveData<UiState<Unit>?> = _state

    fun login(email: String, password: String) {
        if (_state.value == UiState.Loading) return // ignore double taps

        // Login only checks the email format; the domain rule applies to registration.
        val errors = FieldErrors(
            email = Validators.validateEmail(email, allowedDomain = ""),
            password = Validators.validateRequired(password)
        )
        _fieldErrors.value = errors
        if (errors.hasErrors) return

        _state.value = UiState.Loading
        viewModelScope.launch {
            _state.value = try {
                authRepository.login(email.trim(), password)
                UiState.Success(Unit)
            } catch (e: Exception) {
                UiState.Error(ErrorMessages.forAuth(e))
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { LoginViewModel(appContainer().authRepository) }
        }
    }
}
