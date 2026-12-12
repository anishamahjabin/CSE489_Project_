package com.campusconnect.app.ui.common

import android.net.Uri

/**
 * A photo on a create/edit form (Lost & Found, Marketplace): one already saved
 * ([index] in the post's photos) or one just picked with the Photo Picker.
 */
sealed interface PhotoItem {
    data class Saved(val index: Int, val base64: String) : PhotoItem
    data class Picked(val uri: Uri) : PhotoItem
}
