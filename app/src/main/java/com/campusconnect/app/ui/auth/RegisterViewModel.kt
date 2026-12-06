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
 * Registration screen logic. It validates every field with [Validators], then asks
 * [AuthRepository] to create the account and the users/{uid} profile.
 * No email verification step: email + password is all that is needed.
 */
class RegisterViewModel(private val authRepository: AuthRepository) : ViewModel() {

    /** The raw text of the registration form. */
    data class Form(
        val name: String,
        val studentId: String,
        val department: String,
        val email: String,
        val password: String,
        val confirmPassword: String
    )

    data class FieldErrors(
        val name: ValidationError? = null,
        val studentId: ValidationError? = null,
        val department: ValidationError? = null,
        val email: ValidationError? = null,
        val password: ValidationError? = null,
        val confirmPassword: ValidationError? = null
    ) {
        val hasErrors
            get() = listOf(name, studentId, department, email, password, confirmPassword).any { it != null }
    }

    private val _fieldErrors = MutableLiveData(FieldErrors())
    val fieldErrors: LiveData<FieldErrors> = _fieldErrors

    private val _state = MutableLiveData<UiState<Unit>?>(null)
    val state: LiveData<UiState<Unit>?> = _state

    fun register(form: Form) {
        if (_state.value == UiState.Loading) return

        val errors = FieldErrors(
            name = Validators.validateName(form.name),
            studentId = Validators.validateRequired(form.studentId),
            department = Validators.validateRequired(form.department),
            email = Validators.validateEmail(form.email),
            password = Validators.validatePassword(form.password),
            confirmPassword = Validators.validateConfirmPassword(form.password, form.confirmPassword)
        )
        _fieldErrors.value = errors
        if (errors.hasErrors) return

        _state.value = UiState.Loading
        viewModelScope.launch {
            _state.value = try {
                authRepository.register(
                    name = form.name.trim(),
                    studentId = form.studentId.trim(),
                    department = form.department,
                    email = form.email.trim(),
                    password = form.password
                )
                UiState.Success(Unit)
            } catch (e: Exception) {
                UiState.Error(ErrorMessages.forAuth(e))
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { RegisterViewModel(appContainer().authRepository) }
        }
    }
}
