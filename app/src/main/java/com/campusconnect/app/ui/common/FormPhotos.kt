package com.campusconnect.app.ui.common

import android.net.Uri
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.SavedStateHandle
import com.campusconnect.app.util.image.ImageLimits

/**
 * The photo strip of a create/edit form (Lost & Found, Marketplace), for its ViewModel.
 *
 * Which saved photos are kept and which were picked live in [SavedStateHandle], so they survive
 * rotation and process death. The saved photos themselves are never put there (too big): the
 * ViewModel loads them again and passes them to [setSaved].
 */
class FormPhotos(private val savedState: SavedStateHandle) {

    private var savedPhotos: List<String> = emptyList()
    private val keptIndexes: List<Int> get() = savedState[KEY_KEPT] ?: savedPhotos.indices.toList()

    /** Photos just picked with the Photo Picker, in order. */
    val picked: List<Uri> get() = savedState[KEY_PICKED] ?: emptyList()

    /** The saved photos (Base64) that are still on the form. */
    val kept: List<String> get() = keptIndexes.mapNotNull { savedPhotos.getOrNull(it) }

    /** True when photos were picked or saved ones removed (the post's photos must be rewritten). */
    val changed: Boolean get() = picked.isNotEmpty() || kept.size != savedPhotos.size

    /** How many more photos fit. */
    val slotsLeft: Int get() = ImageLimits.MAX_PHOTOS - keptIndexes.size - picked.size

    private val _items = MutableLiveData<List<PhotoItem>>(emptyList())
    val items: LiveData<List<PhotoItem>> = _items

    /** The photos the post already has (edit mode; empty for a new post). */
    fun setSaved(photos: List<String>) {
        savedPhotos = photos
        publish()
    }

    /** Adds picked photos while there is room. Returns false if some did not fit. */
    fun add(uris: List<Uri>): Boolean {
        val slots = slotsLeft
        if (slots > 0) {
            savedState[KEY_PICKED] = ArrayList(picked + uris.take(slots))
            publish()
        }
        return uris.size <= slots
    }

    fun remove(item: PhotoItem) {
        when (item) {
            is PhotoItem.Saved -> savedState[KEY_KEPT] = ArrayList(keptIndexes - item.index)
            is PhotoItem.Picked -> savedState[KEY_PICKED] = ArrayList(picked - item.uri)
        }
        publish()
    }

    private fun publish() {
        _items.value = keptIndexes.mapNotNull { index -> savedPhotos.getOrNull(index)?.let { PhotoItem.Saved(index, it) } } +
            picked.map { PhotoItem.Picked(it) }
    }

    private companion object {
        const val KEY_PICKED = "form_picked"
        const val KEY_KEPT = "form_kept"
    }
}
