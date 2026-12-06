package com.campusconnect.app.data.repository

/** DEMO ONLY: writes the notices and events from [SampleContent]. */
interface SampleDataRepository {

    /** Returns true if saved/confirmed, false if queued offline (Firebase only). */
    suspend fun loadSampleData(): Boolean
}
