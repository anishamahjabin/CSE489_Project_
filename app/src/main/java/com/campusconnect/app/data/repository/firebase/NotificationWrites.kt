package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.model.AppNotification
import com.campusconnect.app.util.Constants
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch

/**
 * Builds notification documents, so repositories can add one to the same batch as the
 * action that causes it (e.g. a chat message and its notification are written together).
 * The shape matches the security rules for notifications/{uid}/items.
 */
internal object NotificationWrites {

    fun newItem(firestore: FirebaseFirestore, toUid: String): DocumentReference =
        firestore.collection(Constants.COLLECTION_NOTIFICATIONS).document(toUid)
            .collection(Constants.COLLECTION_ITEMS).document()

    fun data(
        fromUid: String,
        type: String,
        title: String,
        body: String,
        route: String,
        args: Map<String, String>
    ): Map<String, Any> = mapOf(
        "type" to type,
        "title" to title.take(AppNotification.MAX_TITLE_LENGTH),
        "body" to body.take(AppNotification.MAX_BODY_LENGTH),
        "route" to route,
        "args" to args,
        "read" to false,
        "createdAt" to FieldValue.serverTimestamp(),
        "fromUid" to fromUid
    )

    /** Adds a notification for [toUid] to [batch]. */
    fun WriteBatch.addNotification(
        firestore: FirebaseFirestore,
        fromUid: String,
        toUid: String,
        type: String,
        title: String,
        body: String,
        route: String,
        args: Map<String, String>
    ): WriteBatch = set(newItem(firestore, toUid), data(fromUid, type, title, body, route, args))
}
