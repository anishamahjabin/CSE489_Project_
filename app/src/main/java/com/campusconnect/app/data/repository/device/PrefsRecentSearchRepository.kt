package com.campusconnect.app.data.repository.device

import android.content.Context
import androidx.core.content.edit
import com.campusconnect.app.data.repository.AuthRepository
import com.campusconnect.app.data.repository.RecentSearchRepository
import com.campusconnect.app.util.RecentSearches
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/**
 * Recent searches in a private SharedPreferences file, one JSON list per user id.
 * Used by both backends: search history is a device setting, not shared data.
 */
class PrefsRecentSearchRepository(
    context: Context,
    private val auth: AuthRepository
) : RecentSearchRepository {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Signed out (should not happen on the search screen) = nothing is stored. */
    private val key: String? get() = auth.currentUserId?.let { KEY_PREFIX + it }

    override suspend fun load(): List<String> = withContext(Dispatchers.IO) {
        val key = key ?: return@withContext emptyList()
        val json = prefs.getString(key, null) ?: return@withContext emptyList()
        runCatching {
            val array = JSONArray(json)
            List(array.length()) { array.getString(it) }
        }.getOrDefault(emptyList())
    }

    override suspend fun add(query: String): List<String> {
        val updated = RecentSearches.add(load(), query)
        save(updated)
        return updated
    }

    override suspend fun clear() = save(emptyList())

    private suspend fun save(queries: List<String>) = withContext(Dispatchers.IO) {
        val key = key ?: return@withContext
        prefs.edit { putString(key, JSONArray(queries).toString()) }
    }

    private companion object {
        const val PREFS_NAME = "recent_searches"
        const val KEY_PREFIX = "queries_"
    }
}
