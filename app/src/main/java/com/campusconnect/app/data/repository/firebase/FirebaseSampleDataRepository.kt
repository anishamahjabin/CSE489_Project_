package com.campusconnect.app.data.repository.firebase

import com.campusconnect.app.data.repository.SampleContent
import com.campusconnect.app.data.repository.SampleDataRepository
import com.campusconnect.app.util.Constants
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * DEMO ONLY: writes [SampleContent] to Firestore. The button that calls this is shown
 * only in debug builds AND only to admins (the security rules also allow these writes
 * for admins only). Existing events are skipped so their registeredCount is never reset.
 */
class FirebaseSampleDataRepository(private val firestore: FirebaseFirestore) : SampleDataRepository {

    override suspend fun loadSampleData(): Boolean {
        val eventsRef = firestore.collection(Constants.COLLECTION_EVENTS)
        val noticesRef = firestore.collection(Constants.COLLECTION_NOTICES)
        val events = SampleContent.events()

        // Find sample events that already exist, so we don't overwrite their counts.
        val existingEventIds = events.map { it.id }.filter { id ->
            eventsRef.document(id).get().await().exists()
        }

        val batch = firestore.batch() // all writes succeed or fail together
        // The id is the document id, so it is not written as a field (copy(id = "")).
        SampleContent.notices().forEach { batch.set(noticesRef.document(it.id), it.copy(id = "")) }
        events.filter { it.id !in existingEventIds }
            .forEach { batch.set(eventsRef.document(it.id), it.copy(id = "")) }
        return batch.commit().awaitOrQueuedOffline()
    }
}
