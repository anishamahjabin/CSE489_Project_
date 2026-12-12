package com.campusconnect.app.ui.profile

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlinx.coroutines.launch

/** Loads another student's public profile (the "uid" navigation argument). */
class PublicProfileViewModel(
    savedStateHandle: SavedStateHandle,
    private val userRepository: UserRepository,
    authRepository: AuthRepository
) : ViewModel() {

    val uid: String = savedStateHandle[Router.ARG_USER_ID] ?: ""

    /** True when this is the signed-in user's own profile (no "Report" action). */
    val isMe: Boolean = uid == authRepository.currentUserId

    private val _state = MutableLiveData<UiState<PublicProfile>>()
    val state: LiveData<UiState<PublicProfile>> = _state

    init {
        load()
    }

    fun load() {
        _state.value = UiState.Loading
        viewModelScope.launch {
            _state.value = try {
                userRepository.getPublicProfile(uid)?.let { UiState.Success(it) }
                    ?: UiState.Error(R.string.error_not_found)
            } catch (e: Exception) {
                UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                PublicProfileViewModel(createSavedStateHandle(), container.userRepository, container.authRepository)
            }
        }
    }
}
