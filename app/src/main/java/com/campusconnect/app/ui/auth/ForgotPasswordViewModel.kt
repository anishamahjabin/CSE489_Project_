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

/** Forgot-password logic: validates the email and asks Firebase to send a reset link (Firebase backend only). */
class ForgotPasswordViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _emailError = MutableLiveData<ValidationError?>(null)
    val emailError: LiveData<ValidationError?> = _emailError

    private val _state = MutableLiveData<UiState<Unit>?>(null)
    val state: LiveData<UiState<Unit>?> = _state

    fun sendResetEmail(email: String) {
        if (_state.value == UiState.Loading) return
        val error = Validators.validateEmail(email, allowedDomain = "")
        _emailError.value = error
        if (error != null) return

        _state.value = UiState.Loading
        viewModelScope.launch {
            _state.value = try {
                authRepository.sendPasswordReset(email.trim())
                UiState.Success(Unit)
            } catch (e: Exception) {
                UiState.Error(ErrorMessages.forAuth(e))
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { ForgotPasswordViewModel(appContainer().authRepository) }
        }
    }
}
