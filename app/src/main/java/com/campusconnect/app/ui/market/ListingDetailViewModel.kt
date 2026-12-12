package com.campusconnect.app.ui.market

import androidx.annotation.StringRes
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.campusconnect.app.R
import com.campusconnect.app.data.model.ChatPartner
import com.campusconnect.app.data.model.Listing
import com.campusconnect.app.data.model.PublicProfile
import com.campusconnect.app.data.model.Rating
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.data.repository.UserRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.PostValidators
import com.campusconnect.app.util.Ratings
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * One listing: details, photos, the seller's card and the actions
 * (buyer: save, message, rate after buying; seller: reserve, mark sold, delete).
 */
class ListingDetailViewModel(
    savedStateHandle: SavedStateHandle,
    private val repository: MarketplaceRepository,
    private val userRepository: UserRepository,
    authRepository: AuthRepository
) : ViewModel() {

    val listingId: String = savedStateHandle[Router.ARG_LISTING_ID] ?: ""
    private val myUid: String? = authRepository.currentUserId

    data class Detail(
        val listing: Listing,
        val isSeller: Boolean,
        /** The signed-in user is the one the listing was sold to. */
        val isBuyer: Boolean = false,
        /** The signed-in buyer's rating of this sale, if they rated it. */
        val myRating: Rating? = null,
        /** False when the rating could not be checked (offline): "Rate" is not offered then. */
        val ratingKnown: Boolean = true
    ) {
        /** The buyer may rate once. */
        val canRate: Boolean get() = isBuyer && ratingKnown && myRating == null
    }

    private val _state = MutableLiveData<UiState<Detail>>()
    val state: LiveData<UiState<Detail>> = _state

    private val _photos = MutableLiveData<List<String>>()
    val photos: LiveData<List<String>> = _photos

    private val _seller = MutableLiveData<PublicProfile?>()
    val seller: LiveData<PublicProfile?> = _seller

    private val _busy = MutableLiveData(false)
    val busy: LiveData<Boolean> = _busy

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    private val _buyerChoices = MutableLiveData<OneShot<List<ChatPartner>>>()
    /** Fires with the people who chatted about the listing: the seller picks the buyer. */
    val buyerChoices: LiveData<OneShot<List<ChatPartner>>> = _buyerChoices

    private val _closed = MutableLiveData<OneShot<Unit>>()
    val closed: LiveData<OneShot<Unit>> = _closed

    val favorites = Favorites(viewModelScope, repository, _message)

    private val current: Detail? get() = (_state.value as? UiState.Success)?.data
    private var extrasLoaded = false

    init {
        load()
        favorites.refreshIfChanged()
    }

    /** Loads (or reloads after an action) the listing. [quiet] keeps the current content on screen. */
    fun load(quiet: Boolean = false) {
        if (!quiet) _state.value = UiState.Loading
        viewModelScope.launch {
            try {
                val listing = repository.getListing(listingId)
                if (listing == null) {
                    _state.value = UiState.Error(R.string.error_not_found)
                    return@launch
                }
                val isSeller = listing.sellerUid == myUid
                val isBuyer = !isSeller && listing.isSold && listing.soldToUid == myUid
                val rating = if (isBuyer) attempt { repository.getMyRating(listing) } else Result.success(null)
                _state.value = UiState.Success(Detail(
                    listing = listing,
                    isSeller = isSeller,
                    isBuyer = isBuyer,
                    myRating = rating.getOrNull(),
                    ratingKnown = rating.isSuccess
                ))
                if (!extrasLoaded) {
                    extrasLoaded = true
                    loadExtras(listing)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (quiet && current != null) _message.value = OneShot(ErrorMessages.forData(e))
                else _state.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Photos and the seller's public profile; each may fail on its own. */
    private fun loadExtras(listing: Listing) {
        if (listing.photoCount > 0) viewModelScope.launch {
            attempt { repository.getPhotos(listing.id) }.onSuccess { _photos.value = it }
        }
        loadSeller(listing.sellerUid)
    }

    private fun loadSeller(sellerUid: String) {
        viewModelScope.launch {
            _seller.value = attempt { userRepository.getPublicProfile(sellerUid) }.getOrNull()
        }
    }

    fun toggleFavorite() {
        val detail = current ?: return
        if (detail.isSeller) return
        favorites.toggle(detail.listing.id)
    }

    fun setReserved(reserved: Boolean) {
        val detail = current ?: return
        if (!detail.isSeller || detail.listing.isSold) return
        runAction(if (reserved) R.string.listing_marked_reserved else R.string.listing_marked_available) {
            repository.setReserved(detail.listing, reserved)
        }
    }

    /** Step 1 of "Mark as sold": find who chatted about it, then the screen asks who bought it. */
    fun startMarkSold() {
        val detail = current ?: return
        if (!detail.isSeller || detail.listing.isSold || _busy.value == true) return
        _busy.value = true
        viewModelScope.launch {
            // Offline or no chats yet: the seller can still choose "someone else".
            val partners = attempt { repository.getChatPartners(detail.listing.id) }.getOrDefault(emptyList())
            _busy.value = false
            _buyerChoices.value = OneShot(partners)
        }
    }

    /** Step 2: [buyer] null = sold to someone outside the app (nobody can rate). */
    fun markSold(buyer: ChatPartner?) {
        val detail = current ?: return
        if (!detail.isSeller || detail.listing.isSold) return
        runAction(R.string.listing_marked_sold) { repository.markSold(detail.listing, buyer) }
    }

    fun rateSeller(stars: Int, comment: String) {
        val detail = current ?: return
        if (!detail.canRate || !Ratings.isValidStars(stars) || PostValidators.ratingComment(comment) != null) return
        runAction(R.string.rating_sent, after = { loadSeller(detail.listing.sellerUid) }) {
            repository.rateSeller(detail.listing, stars, comment)
        }
    }

    fun delete() {
        val detail = current ?: return
        if (!detail.isSeller || _busy.value == true) return
        _busy.value = true
        viewModelScope.launch {
            try {
                repository.deleteListing(detail.listing.id)
                ContentChanges.bump(ContentChanges.Topic.LISTINGS)
                _closed.value = OneShot(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _busy.value = false
            }
        }
    }

    /**
     * Runs [action], then shows [successMessage] and reloads the listing quietly;
     * [after] refreshes anything else the action changed (the seller's rating).
     */
    private fun runAction(@StringRes successMessage: Int, after: () -> Unit = {}, action: suspend () -> Unit) {
        if (_busy.value == true) return
        _busy.value = true
        viewModelScope.launch {
            try {
                action()
                ContentChanges.bump(ContentChanges.Topic.LISTINGS)
                _message.value = OneShot(successMessage)
                load(quiet = true)
                after()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _busy.value = false
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ListingDetailViewModel(
                    createSavedStateHandle(), container.marketplaceRepository,
                    container.userRepository, container.authRepository
                )
            }
        }
    }
}
