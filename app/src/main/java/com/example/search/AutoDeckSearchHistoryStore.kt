package com.example.search

import android.content.Context
import org.json.JSONArray

/**
 * Persists recent AutoDeck Search queries locally (offline, capped, deduplicated).
 */
class AutoDeckSearchHistoryStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun readRecentQueries(): List<String> =
        decode(prefs.getString(KEY_RECENT_QUERIES, null))

    @Synchronized
    fun recordQuery(rawQuery: String): List<String> {
        val trimmed = rawQuery.trim().take(60)
        if (trimmed.length < 2) return readRecentQueries()
        val updated = (listOf(trimmed) + readRecentQueries().filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(MAX_RECENT_QUERIES)
        prefs.edit().putString(KEY_RECENT_QUERIES, encode(updated)).apply()
        return updated
    }

    @Synchronized
    fun removeQuery(rawQuery: String): List<String> {
        val updated = readRecentQueries().filterNot { it.equals(rawQuery.trim(), ignoreCase = true) }
        prefs.edit().putString(KEY_RECENT_QUERIES, encode(updated)).apply()
        return updated
    }

    @Synchronized
    fun clearAll() {
        prefs.edit().remove(KEY_RECENT_QUERIES).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_search_history"
        private const val KEY_RECENT_QUERIES = "recent_queries_json"
        private const val MAX_RECENT_QUERIES = 12

        fun encode(queries: List<String>): String =
            JSONArray(queries.take(MAX_RECENT_QUERIES)).toString()

        fun decode(rawJson: String?): List<String> {
            if (rawJson.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(rawJson)
                buildList<String> {
                    for (i in 0 until arr.length()) {
                        val q = arr.optString(i).trim()
                        if (q.isNotEmpty() && none { it.equals(q, ignoreCase = true) }) {
                            add(q)
                        }
                    }
                }.take(MAX_RECENT_QUERIES)
            }.getOrDefault(emptyList())
        }
    }
}
