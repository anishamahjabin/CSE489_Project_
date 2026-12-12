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
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/** Loads a student's public profile (the "uid" navigation argument) and what they are selling. */
class PublicProfileViewModel(
    savedStateHandle: SavedStateHandle,
    private val userRepository: UserRepository,
    private val marketplaceRepository: MarketplaceRepository,
    authRepository: AuthRepository
) : ViewModel() {

    val uid: String = savedStateHandle[Router.ARG_USER_ID] ?: ""

    /** True when this is the signed-in user's own profile (no "Report" action). */
    val isMe: Boolean = uid == authRepository.currentUserId

    private val _state = MutableLiveData<UiState<PublicProfile>>()
    val state: LiveData<UiState<PublicProfile>> = _state

    private val _listings = MutableLiveData<List<Listing>?>()
    /** Their available and reserved listings (first page only); null while loading or if it failed. */
    val listings: LiveData<List<Listing>?> = _listings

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
        viewModelScope.launch {
            _listings.value = try {
                marketplaceRepository.getListingsBySeller(uid, activeOnly = true).items
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                PublicProfileViewModel(
                    createSavedStateHandle(), container.userRepository,
                    container.marketplaceRepository, container.authRepository
                )
            }
        }
    }
}
