package com.campusconnect.app.data.repository

/**
 * The signed-in user's recent search queries, newest first. They stay on this phone only
 * (never uploaded) and are kept separately for each account that signs in here.
 */
interface RecentSearchRepository {

    suspend fun load(): List<String>

    /** Remembers [query] (see [com.campusconnect.app.util.RecentSearches.add]); returns the new list. */
    suspend fun add(query: String): List<String>

    suspend fun clear()
}
