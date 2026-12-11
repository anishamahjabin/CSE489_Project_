package com.campusconnect.app.data.repository.firebase

import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.QuerySnapshot

/**
 * When Firestore cannot reach the server it answers a query from its on-device cache.
 * If nothing was cached yet, that answer is EMPTY, which the screen would show as
 * "No notices yet". Treat that case as "offline" instead, so the user sees an error
 * with Retry rather than a misleading empty state.
 */
internal fun QuerySnapshot.requireServerOrCache(): QuerySnapshot {
    if (isEmpty && metadata.isFromCache) {
        throw FirebaseFirestoreException(
            "Offline and nothing cached for this query",
            FirebaseFirestoreException.Code.UNAVAILABLE
        )
    }
    return this
}
