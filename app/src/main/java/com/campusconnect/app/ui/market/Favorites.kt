package com.campusconnect.app.ui.market

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.campusconnect.app.R
import com.campusconnect.app.data.repository.MarketplaceRepository
import com.campusconnect.app.util.ContentChanges
import com.campusconnect.app.util.ErrorMessages
import com.campusconnect.app.util.OneShot
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The hearts on Marketplace cards, for a ViewModel (Market, Saved, Search).
 * Loads the saved ids once (one small query) and flips a heart at once when tapped; if the
 * save fails, the heart flips back and [message] explains why.
 */
class Favorites(
    private val scope: CoroutineScope,
    private val repository: MarketplaceRepository,
    private val message: MutableLiveData<OneShot<Int>>
) {
    private val _ids = MutableLiveData<Set<String>>(emptySet())
    val ids: LiveData<Set<String>> = _ids

    private var seenVersion = -1

    /** Loads the ids the first time, and again when another screen changed them. */
    fun refreshIfChanged() {
        val version = ContentChanges.version(ContentChanges.Topic.FAVORITES)
        if (version == seenVersion) return
        seenVersion = version
        scope.launch {
            try {
                _ids.value = repository.getFavoriteIds()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                seenVersion = -1 // hearts stay empty; try again next time
            }
        }
    }

    fun isSaved(listingId: String): Boolean = listingId in _ids.value.orEmpty()

    /** Flips the heart of [listingId]. */
    fun toggle(listingId: String) = set(listingId, save = !isSaved(listingId))

    /**
     * Saves ([save] = true) or un-saves [listingId]; [onChanged] runs after the change is stored.
     * [quiet] = no "Saved" / "Removed" message (the screen shows its own, e.g. with Undo).
     */
    fun set(listingId: String, save: Boolean, quiet: Boolean = false, onChanged: () -> Unit = {}) {
        _ids.value = if (save) _ids.value.orEmpty() + listingId else _ids.value.orEmpty() - listingId
        scope.launch {
            try {
                repository.setFavorite(listingId, save)
                ContentChanges.bump(ContentChanges.Topic.FAVORITES)
                seenVersion = ContentChanges.version(ContentChanges.Topic.FAVORITES)
                if (!quiet) message.value = OneShot(if (save) R.string.listing_saved else R.string.listing_unsaved)
                onChanged()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ids.value = if (save) _ids.value.orEmpty() - listingId else _ids.value.orEmpty() + listingId
                message.value = OneShot(ErrorMessages.forData(e))
            }
        }
    }
}
