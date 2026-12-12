package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.util.Constants
import com.campusconnect.app.util.image.PreparedImages
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.WriteBatch

/**
 * Writes the full photos of a post (Lost & Found or listing) into its "photos" subcollection,
 * one Base64 document per photo, in the same batch as the post itself.
 * The shape (data + index) matches the security rules for photos/{0..2}.
 */
internal object PhotoWrites {
    const val FIELD_DATA = "data"
    const val FIELD_INDEX = "index"

    /** Photo n goes to photos/{n}; slots from an earlier, longer photo list are deleted. */
    fun write(batch: WriteBatch, post: DocumentReference, images: PreparedImages, previousCount: Int) {
        val photos = post.collection(Constants.COLLECTION_PHOTOS)
        images.photosBase64.forEachIndexed { index, data ->
            batch.set(photos.document(index.toString()), mapOf(FIELD_DATA to data, FIELD_INDEX to index))
        }
        for (index in images.photoCount until maxOf(previousCount, images.photoCount)) {
            batch.delete(photos.document(index.toString()))
        }
    }
}
