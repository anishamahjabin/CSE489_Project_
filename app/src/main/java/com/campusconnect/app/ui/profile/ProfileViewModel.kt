package com.campusconnect.app.ui.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.User
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.SampleDataRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.ValidationError
import com.campusconnect.app.util.Validators
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.launch

/**
 * Profile tab logic.
 *
 * - [profile]: the user's users/{uid} document (Loading / Success / Error).
 * - [emailVerified]: drives the "verify your email" banner.
 * - [saving] / [nameError] / [departmentError]: the edit form.
 * - [message]: one-time Snackbar messages.
 *
 * Only name and department can be edited; student ID and email are read-only
 * (the Firestore rules enforce this too).
 */
class ProfileViewModel(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val sampleDataRepository: SampleDataRepository
) : ViewModel() {

    private val _profile = MutableLiveData<UiState<User>>()
    val profile: LiveData<UiState<User>> = _profile

    private val _emailVerified = MutableLiveData(authRepository.currentUser?.isEmailVerified == true)
    val emailVerified: LiveData<Boolean> = _emailVerified

    private val _saving = MutableLiveData(false)
    val saving: LiveData<Boolean> = _saving

    private val _nameError = MutableLiveData<ValidationError?>(null)
    val nameError: LiveData<ValidationError?> = _nameError

    private val _departmentError = MutableLiveData<ValidationError?>(null)
    val departmentError: LiveData<ValidationError?> = _departmentError

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    /**
     * True once the edit fields were filled from the loaded profile.
     * Prevents overwriting what the user is typing when the screen rotates.
     */
    var formFilled = false

    private val uid: String? get() = authRepository.currentUser?.uid

    init {
        loadProfile()
    }

    fun loadProfile() {
        val uid = uid ?: return
        _profile.value = UiState.Loading
        viewModelScope.launch {
            _profile.value = try {
                val user = userRepository.getUser(uid)
                if (user != null) UiState.Success(user) else UiState.Error(R.string.error_profile_missing)
            } catch (e: Exception) {
                UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    fun saveProfile(name: String, department: String) {
        val uid = uid ?: return
        if (_saving.value == true) return

        val nameErr = Validators.validateName(name)
        val deptErr = Validators.validateRequired(department)
        _nameError.value = nameErr
        _departmentError.value = deptErr
        if (nameErr != null || deptErr != null) return

        _saving.value = true
        viewModelScope.launch {
            try {
                val confirmed = userRepository.updateProfile(uid, name.trim(), department)
                // Keep the displayed profile in sync with what was saved.
                (_profile.value as? UiState.Success)?.data?.let {
                    _profile.value = UiState.Success(it.copy(name = name.trim(), department = department))
                }
                showMessage(if (confirmed) R.string.profile_saved else R.string.profile_saved_offline)
            } catch (e: Exception) {
                showMessage(ErrorMessages.forData(e))
            } finally {
                _saving.value = false
            }
        }
    }

    fun resendVerificationEmail() {
        viewModelScope.launch {
            try {
                authRepository.sendVerificationEmail()
                showMessage(R.string.verification_sent)
            } catch (e: Exception) {
                showMessage(ErrorMessages.forAuth(e))
            }
        }
    }

    /** Called after the user clicked the link in the email ("I've verified"). */
    fun refreshVerificationStatus() {
        viewModelScope.launch {
            try {
                val verified = authRepository.reloadIsEmailVerified()
                _emailVerified.value = verified
                showMessage(if (verified) R.string.verification_done else R.string.verification_not_yet)
            } catch (e: Exception) {
                showMessage(ErrorMessages.forAuth(e))
            }
        }
    }

    /** Debug + admin only: writes demo notices and events (see SampleDataRepository). */
    fun loadSampleData() {
        if (_saving.value == true) return
        _saving.value = true
        viewModelScope.launch {
            try {
                val confirmed = sampleDataRepository.loadSampleData()
                showMessage(if (confirmed) R.string.sample_data_loaded else R.string.sample_data_offline)
            } catch (e: Exception) {
                showMessage(ErrorMessages.forData(e))
            } finally {
                _saving.value = false
            }
        }
    }

    fun logout() = authRepository.logout()

    private fun showMessage(resId: Int) {
        _message.value = OneShot(resId)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ProfileViewModel(
                    container.authRepository, container.userRepository, container.sampleDataRepository
                )
            }
        }
    }
}
