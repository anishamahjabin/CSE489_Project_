package com.campusconnect.app.data.repository.local

import com.campusconnect.app.data.repository.SampleContent
import com.campusconnect.app.data.repository.SampleDataRepository

/** Phone-only [SampleDataRepository]: re-adds [SampleContent] (existing events keep their counts). */
class LocalSampleDataRepository(private val store: LocalStore) : SampleDataRepository {

    override suspend fun loadSampleData(): Boolean {
        store.update { data ->
            val notices = data.section(LocalStore.NOTICES)
            SampleContent.notices().forEach { notices.put(it.id, it.toJson()) }
            val events = data.section(LocalStore.EVENTS)
            SampleContent.events().filter { !events.has(it.id) }.forEach { events.put(it.id, it.toJson()) }
        }
        return true
    }
}
