package com.campusconnect.app.ui.market

import android.net.Uri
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
import com.campusconnect.app.data.model.ListingDraft
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.EmailVerification
import com.campusconnect.app.ui.common.FormPhotos
import com.campusconnect.app.ui.common.PhotoItem
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.FieldError
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.PostValidators
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import com.campusconnect.app.util.image.ImagePreparer
import com.campusconnect.app.util.image.ImageTooLargeException
import com.campusconnect.app.util.image.PreparedImages
import java.io.IOException
import kotlinx.coroutines.launch

/**
 * Create or edit a listing ("listingId" argument null = create). "Preview" validates the form
 * and shows how buyers will see it; "Post" in the preview saves it.
 *
 * Choices (condition, category, meetup spots, negotiable, photos) live in [SavedStateHandle];
 * the text fields keep their own text across rotation and are passed in when needed.
 */
class ListingEditViewModel(
    private val savedState: SavedStateHandle,
    private val repository: MarketplaceRepository,
    private val imagePreparer: ImagePreparer,
    val emailVerification: EmailVerification
) : ViewModel() {

    enum class Field { TITLE, DESCRIPTION, PRICE, CONDITION, CATEGORY, MEETUP }

    data class Saved(val listingId: String, val offline: Boolean)

    val listingId: String? = savedState[Router.ARG_LISTING_ID]
    val isEditing: Boolean get() = listingId != null

    val condition: String? get() = savedState[KEY_CONDITION]
    val category: String? get() = savedState[KEY_CATEGORY]
    val meetupSpots: List<String> get() = savedState[KEY_MEETUP] ?: emptyList()
    val negotiable: Boolean get() = savedState[KEY_NEGOTIABLE] ?: false

    private val formPhotos = FormPhotos(savedState)
    val photos: LiveData<List<PhotoItem>> = formPhotos.items
    val photoSlotsLeft: Int get() = formPhotos.slotsLeft

    private val _loadState = MutableLiveData<UiState<Unit>>()
    val loadState: LiveData<UiState<Unit>> = _loadState

    private val _prefill = MutableLiveData<OneShot<Listing>>()
    /** Edit mode: fills the text fields once (not again after rotation). */
    val prefill: LiveData<OneShot<Listing>> = _prefill

    private val _errors = MutableLiveData<Map<Field, FieldError>>(emptyMap())
    val errors: LiveData<Map<Field, FieldError>> = _errors

    private val _preview = MutableLiveData<OneShot<ListingDraft>>()
    /** Fires with the valid draft: the screen shows the preview. */
    val preview: LiveData<OneShot<ListingDraft>> = _preview

    private val _saving = MutableLiveData(false)
    val saving: LiveData<Boolean> = _saving

    private val _saved = MutableLiveData<OneShot<Saved>>()
    val saved: LiveData<OneShot<Saved>> = _saved

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    init {
        if (isEditing) load() else _loadState.value = UiState.Success(Unit)
    }

    fun load() {
        val id = listingId ?: return
        _loadState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val listing = repository.getListing(id)
                if (listing == null || listing.isSold) {
                    _loadState.value = UiState.Error(R.string.error_not_found)
                    return@launch
                }
                val savedPhotos = if (listing.photoCount > 0) repository.getPhotos(id) else emptyList()
                if (savedState.get<Boolean>(KEY_PREFILLED) != true) {
                    savedState[KEY_PREFILLED] = true
                    savedState[KEY_CONDITION] = listing.condition
                    savedState[KEY_CATEGORY] = listing.category
                    savedState[KEY_MEETUP] = ArrayList(listing.meetupSpots)
                    savedState[KEY_NEGOTIABLE] = listing.negotiable
                    _prefill.value = OneShot(listing)
                }
                formPhotos.setSaved(savedPhotos)
                _loadState.value = UiState.Success(Unit)
            } catch (e: Exception) {
                _loadState.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    fun setCondition(value: String?) {
        savedState[KEY_CONDITION] = value
        clearError(Field.CONDITION)
    }

    fun setCategory(value: String?) {
        savedState[KEY_CATEGORY] = value
        clearError(Field.CATEGORY)
    }

    fun setMeetupSpot(spot: String, selected: Boolean) {
        val spots = meetupSpots.toMutableList()
        if (selected && spot !in spots) spots += spot
        if (!selected) spots -= spot
        // Keep the order of Constants.CAMPUS_LOCATIONS, whatever the tapping order.
        savedState[KEY_MEETUP] = ArrayList(Constants.CAMPUS_LOCATIONS.filter { it in spots })
        clearError(Field.MEETUP)
    }

    fun setNegotiable(value: Boolean) {
        savedState[KEY_NEGOTIABLE] = value
    }

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        if (!formPhotos.add(uris)) _message.value = OneShot(R.string.photos_limit)
    }

    fun removePhoto(item: PhotoItem) = formPhotos.remove(item)

    fun clearError(field: Field) {
        val current = _errors.value.orEmpty()
        if (field in current) _errors.value = current - field
    }

    /** Validates the form; when valid, [preview] fires with the draft. */
    fun showPreview(title: String, description: String, priceText: String) {
        if (emailVerification.mustVerify) {
            _message.value = OneShot(R.string.verify_email_needed)
            return
        }
        validate(title, description, priceText)?.let { _preview.value = OneShot(it) }
    }

    /** "Post" / "Save changes" in the preview: validates again and saves. */
    fun save(title: String, description: String, priceText: String) {
        if (_saving.value == true || emailVerification.mustVerify) return
        val draft = validate(title, description, priceText) ?: return
        _saving.value = true
        viewModelScope.launch {
            try {
                val images = if (!isEditing || formPhotos.changed) imagePreparer.prepare(formPhotos.kept, formPhotos.picked) else null
                val id = listingId
                val result = if (id != null) repository.updateListing(id, draft, images)
                else repository.createListing(draft, images ?: PreparedImages.NONE)
                ContentChanges.bump(ContentChanges.Topic.LISTINGS)
                _saved.value = OneShot(Saved(result.id, offline = !result.confirmed))
            } catch (_: ImageTooLargeException) {
                _message.value = OneShot(R.string.error_image_too_large)
            } catch (_: IOException) {
                _message.value = OneShot(R.string.error_image_read)
            } catch (e: Exception) {
                _message.value = OneShot(ErrorMessages.forData(e))
            } finally {
                _saving.value = false
            }
        }
    }

    /** Checks every field; returns the draft, or null after showing the errors. */
    private fun validate(title: String, description: String, priceText: String): ListingDraft? {
        val (price, priceError) = PostValidators.price(priceText)
        val errors = buildMap {
            PostValidators.title(title)?.let { put(Field.TITLE, it) }
            PostValidators.description(description)?.let { put(Field.DESCRIPTION, it) }
            priceError?.let { put(Field.PRICE, it) }
            PostValidators.choice(condition, Listing.CONDITIONS)?.let { put(Field.CONDITION, it) }
            PostValidators.choice(category, Constants.LISTING_CATEGORIES)?.let { put(Field.CATEGORY, it) }
            PostValidators.meetupSpots(meetupSpots, Constants.CAMPUS_LOCATIONS)?.let { put(Field.MEETUP, it) }
        }
        _errors.value = errors
        if (errors.isNotEmpty() || price == null) return null
        return ListingDraft(
            title = title.trim(), description = description.trim(), priceBdt = price, negotiable = negotiable,
            condition = condition.orEmpty(), category = category.orEmpty(), meetupSpots = meetupSpots
        )
    }

    companion object {
        private const val KEY_CONDITION = "form_condition"
        private const val KEY_CATEGORY = "form_category"
        private const val KEY_MEETUP = "form_meetup"
        private const val KEY_NEGOTIABLE = "form_negotiable"
        private const val KEY_PREFILLED = "form_prefilled"

        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                ListingEditViewModel(
                    createSavedStateHandle(), container.marketplaceRepository, container.imagePreparer,
                    EmailVerification(container.postingPolicy, container.authRepository, container.userRepository)
                )
            }
        }
    }
}
