package com.campusconnect.app.ui.lostfound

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
import com.campusconnect.app.data.model.LostFoundDraft
import com.campusconnect.app.data.model.LostFoundPost
import com.campusconnect.app.data.repository.LostFoundRepository
import com.campusconnect.app.ui.Router
import com.campusconnect.app.ui.common.EmailVerification
import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.DateFormats
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.FieldError
import com.campusconnect.app.util.OneShot
import com.campusconnect.app.util.PostValidators
import com.campusconnect.app.util.UiState
import com.campusconnect.app.util.appContainer
import com.campusconnect.app.util.image.ImageLimits
import com.campusconnect.app.util.image.ImagePreparer
import com.campusconnect.app.util.image.ImageTooLargeException
import com.campusconnect.app.util.image.PreparedImages
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * Create or edit a Lost & Found post ("postId" argument null = create).
 *
 * Choices (type, category, location, date, photos) live in [SavedStateHandle]; the text fields
 * keep their own text across rotation, so they are read only when Save is tapped.
 * Existing photos are never put in the saved state (too big): only which of them are kept.
 */
class LostFoundEditViewModel(
    private val savedState: SavedStateHandle,
    private val repository: LostFoundRepository,
    private val imagePreparer: ImagePreparer,
    val emailVerification: EmailVerification,
    private val today: () -> LocalDate = { LocalDate.now() }
) : ViewModel() {

    enum class Field { TITLE, DESCRIPTION, CATEGORY, LOCATION, DATE, PROOF }

    /** A photo on the form: one already saved ([index] in the post) or one just picked. */
    sealed interface PhotoItem {
        data class Saved(val index: Int, val base64: String) : PhotoItem
        data class Picked(val uri: Uri) : PhotoItem
    }

    /** After a successful save: the post id, and whether it is only saved on this device for now. */
    data class Saved(val postId: String, val offline: Boolean)

    val postId: String? = savedState[Router.ARG_POST_ID]
    val isEditing: Boolean get() = postId != null

    val type: String
        get() = savedState[KEY_TYPE] ?: savedState[Router.ARG_LOST_FOUND_TYPE] ?: LostFoundPost.TYPE_LOST
    val category: String? get() = savedState[KEY_CATEGORY]
    val location: String? get() = savedState[KEY_LOCATION]
    val date: LocalDate get() = savedState.get<Long>(KEY_DATE)?.let { LocalDate.ofEpochDay(it) } ?: today()

    private val picked: List<Uri> get() = savedState[KEY_PICKED] ?: emptyList()
    private var savedPhotos: List<String> = emptyList()
    private val keptIndexes: List<Int> get() = savedState[KEY_KEPT] ?: savedPhotos.indices.toList()

    private val _loadState = MutableLiveData<UiState<Unit>>()
    /** Edit mode: loading the post first. Create mode: ready at once. */
    val loadState: LiveData<UiState<Unit>> = _loadState

    private val _prefill = MutableLiveData<OneShot<LostFoundPost>>()
    /** Edit mode: fills the text fields once (not again after rotation). */
    val prefill: LiveData<OneShot<LostFoundPost>> = _prefill

    private val _photos = MutableLiveData<List<PhotoItem>>(emptyList())
    val photos: LiveData<List<PhotoItem>> = _photos

    private val _errors = MutableLiveData<Map<Field, FieldError>>(emptyMap())
    val errors: LiveData<Map<Field, FieldError>> = _errors

    private val _saving = MutableLiveData(false)
    val saving: LiveData<Boolean> = _saving

    private val _saved = MutableLiveData<OneShot<Saved>>()
    val saved: LiveData<OneShot<Saved>> = _saved

    private val _message = MutableLiveData<OneShot<Int>>()
    val message: LiveData<OneShot<Int>> = _message

    init {
        if (isEditing) load() else {
            _loadState.value = UiState.Success(Unit)
            publishPhotos()
        }
    }

    fun load() {
        val id = postId ?: return
        _loadState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val post = repository.getPost(id)
                if (post == null) {
                    _loadState.value = UiState.Error(R.string.error_not_found)
                    return@launch
                }
                savedPhotos = if (post.photoCount > 0) repository.getPhotos(id) else emptyList()
                if (savedState.get<Boolean>(KEY_PREFILLED) != true) {
                    savedState[KEY_PREFILLED] = true
                    savedState[KEY_TYPE] = post.type
                    savedState[KEY_CATEGORY] = post.category
                    savedState[KEY_LOCATION] = post.locationName
                    post.eventDate?.let { savedState[KEY_DATE] = DateFormats.localDate(it).toEpochDay() }
                    _prefill.value = OneShot(post)
                }
                publishPhotos()
                _loadState.value = UiState.Success(Unit)
            } catch (e: Exception) {
                _loadState.value = UiState.Error(ErrorMessages.forData(e))
            }
        }
    }

    fun setType(value: String) {
        if (isEditing) return // the type of an existing post cannot change
        savedState[KEY_TYPE] = value
        clearError(Field.PROOF)
    }

    fun setCategory(value: String?) {
        savedState[KEY_CATEGORY] = value
        clearError(Field.CATEGORY)
    }

    fun setLocation(value: String) {
        savedState[KEY_LOCATION] = value
        clearError(Field.LOCATION)
    }

    fun setDate(value: LocalDate) {
        savedState[KEY_DATE] = value.toEpochDay()
        clearError(Field.DATE)
    }

    /** How many more photos can be added. */
    val photoSlotsLeft: Int get() = ImageLimits.MAX_PHOTOS - keptIndexes.size - picked.size

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val slots = photoSlotsLeft
        if (uris.size > slots) _message.value = OneShot(R.string.photos_limit)
        if (slots <= 0) return
        savedState[KEY_PICKED] = ArrayList(picked + uris.take(slots))
        publishPhotos()
    }

    fun removePhoto(item: PhotoItem) {
        when (item) {
            is PhotoItem.Saved -> savedState[KEY_KEPT] = ArrayList(keptIndexes - item.index)
            is PhotoItem.Picked -> savedState[KEY_PICKED] = ArrayList(picked - item.uri)
        }
        publishPhotos()
    }

    fun clearError(field: Field) {
        val current = _errors.value.orEmpty()
        if (field in current) _errors.value = current - field
    }

    /** Validates everything and saves. The text fields are passed in from the screen. */
    fun save(title: String, description: String, proofQuestion: String) {
        if (_saving.value == true) return
        if (emailVerification.mustVerify) {
            _message.value = OneShot(R.string.verify_email_needed)
            return
        }
        val isFound = type == LostFoundPost.TYPE_FOUND
        val errors = buildMap {
            PostValidators.title(title)?.let { put(Field.TITLE, it) }
            PostValidators.description(description)?.let { put(Field.DESCRIPTION, it) }
            PostValidators.choice(category, Constants.LOST_FOUND_CATEGORIES)?.let { put(Field.CATEGORY, it) }
            PostValidators.choice(location, Constants.CAMPUS_LOCATIONS)?.let { put(Field.LOCATION, it) }
            PostValidators.pastDate(date.toEpochDay(), today().toEpochDay())?.let { put(Field.DATE, it) }
            PostValidators.proofQuestion(proofQuestion, isFound)?.let { put(Field.PROOF, it) }
        }
        _errors.value = errors
        if (errors.isNotEmpty()) return

        val draft = LostFoundDraft(
            type = type, title = title, description = description,
            category = category.orEmpty(), locationName = location.orEmpty(),
            eventDate = DateFormats.startOfDay(date), proofQuestion = proofQuestion
        )
        _saving.value = true
        viewModelScope.launch {
            try {
                val kept = keptIndexes.mapNotNull { savedPhotos.getOrNull(it) }
                val photosChanged = !isEditing || picked.isNotEmpty() || kept.size != savedPhotos.size
                val images = if (photosChanged) imagePreparer.prepare(kept, picked) else null
                val id = postId
                val result = if (id != null) repository.updatePost(id, draft, images)
                else repository.createPost(draft, images ?: PreparedImages.NONE)
                ContentChanges.bump(ContentChanges.Topic.LOST_FOUND)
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

    private fun publishPhotos() {
        _photos.value = keptIndexes.mapNotNull { index -> savedPhotos.getOrNull(index)?.let { PhotoItem.Saved(index, it) } } +
            picked.map { PhotoItem.Picked(it) }
    }

    companion object {
        private const val KEY_TYPE = "form_type"
        private const val KEY_CATEGORY = "form_category"
        private const val KEY_LOCATION = "form_location"
        private const val KEY_DATE = "form_date"
        private const val KEY_PICKED = "form_picked"
        private const val KEY_KEPT = "form_kept"
        private const val KEY_PREFILLED = "form_prefilled"

        val Factory = viewModelFactory {
            initializer {
                val container = appContainer()
                LostFoundEditViewModel(
                    createSavedStateHandle(), container.lostFoundRepository, container.imagePreparer,
                    EmailVerification(container.postingPolicy, container.authRepository, container.userRepository)
                )
            }
        }
    }
}
