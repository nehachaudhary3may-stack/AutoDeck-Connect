package com.example.knowledge

import android.content.Context
import org.json.JSONArray

/**
 * Local-only SharedPreferences store for favourite knowledge articles and recent offline searches.
 */
class OfflineKnowledgeStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadFavourites(): Set<String> =
        prefs.getStringSet(KEY_FAVOURITES, emptySet())?.toSet().orEmpty()

    fun toggleFavourite(articleId: String): Set<String> {
        val current = loadFavourites().toMutableSet()
        if (!current.add(articleId)) {
            current.remove(articleId)
        }
        prefs.edit().putStringSet(KEY_FAVOURITES, current).apply()
        return current
    }

    fun loadRecentSearches(): List<String> {
        val raw = prefs.getString(KEY_RECENT_SEARCHES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotBlank()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun recordRecentSearch(query: String): List<String> {
        val clean = query.trim()
        if (clean.length < 2) return loadRecentSearches()
        val updated = (listOf(clean) + loadRecentSearches().filterNot {
            it.equals(clean, ignoreCase = true)
        }).take(MAX_RECENT_SEARCHES)
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit().putString(KEY_RECENT_SEARCHES, arr.toString()).apply()
        return updated
    }

    fun clearRecentSearches(): List<String> {
        prefs.edit().remove(KEY_RECENT_SEARCHES).apply()
        return emptyList()
    }

    fun loadLastViewedArticleId(): String? =
        prefs.getString(KEY_LAST_VIEWED, null)

    fun saveLastViewedArticleId(articleId: String) {
        prefs.edit().putString(KEY_LAST_VIEWED, articleId).apply()
    }

    companion object {
        private const val PREFS_NAME = "autodeck_offline_knowledge_prefs"
        private const val KEY_FAVOURITES = "favourite_article_ids"
        private const val KEY_RECENT_SEARCHES = "recent_search_queries"
        private const val KEY_LAST_VIEWED = "last_viewed_article_id"
        private const val MAX_RECENT_SEARCHES = 6
    }
}
