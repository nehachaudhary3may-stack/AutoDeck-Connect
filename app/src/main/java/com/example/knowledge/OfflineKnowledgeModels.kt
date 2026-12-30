package com.example.knowledge

import androidx.compose.runtime.Immutable
import java.util.Locale

enum class KnowledgeCategory(
    val key: String,
    val label: String,
    val shortLabel: String
) {
    ALL("all", "All Topics", "All"),
    FAVOURITES("favourites", "Favourites", "Saved"),
    AUTODECK_FEATURES("autodeck_features", "AutoDeck Features", "AutoDeck"),
    VEHICLE_MAINTENANCE("vehicle_maintenance", "Vehicle Maintenance", "Maintenance"),
    DASHBOARD_HELP("dashboard_help", "Dashboard & Help", "Dashboard"),
    EMERGENCY("emergency", "Emergency Info", "Emergency")
}

/**
 * Clearly separates verified AutoDeck/vehicle-profile facts from general automotive guidance.
 */
enum class KnowledgeSourceType(
    val label: String,
    val description: String
) {
    AUTODECK_VERIFIED(
        label = "AutoDeck Verified",
        description = "Confirmed workflow for this AutoDeck application."
    ),
    VEHICLE_PROFILE_VERIFIED(
        label = "Vehicle / India Verified",
        description = "Based on India statutory info (112) or your configured 2020 Hyundai Creta E profile."
    ),
    GENERAL_GUIDANCE(
        label = "General Guidance",
        description = "General automotive advice — verify model-specific specs in your official Hyundai Owner's Manual."
    )
}

@Immutable
data class KnowledgeArticle(
    val id: String,
    val title: String,
    val summary: String,
    val bodyPoints: List<String>,
    val category: KnowledgeCategory,
    val sourceType: KnowledgeSourceType,
    val sourceNote: String,
    val tags: List<String>,
    val voiceSummary: String,
    val relatedRoute: String? = null,
    val relatedRouteLabel: String? = null
)

@Immutable
data class KnowledgeSearchResult(
    val article: KnowledgeArticle,
    val score: Int
)

/**
 * Lightweight, 100% offline weighted token search engine over locally bundled articles.
 */
object KnowledgeSearchEngine {

    fun filterAndRank(
        articles: List<KnowledgeArticle>,
        query: String,
        selectedCategory: KnowledgeCategory,
        favouriteIds: Set<String>
    ): List<KnowledgeArticle> {
        val scoped = when (selectedCategory) {
            KnowledgeCategory.ALL -> articles
            KnowledgeCategory.FAVOURITES -> articles.filter { it.id in favouriteIds }
            else -> articles.filter { it.category == selectedCategory }
        }

        val cleanQuery = normalize(query)
        if (cleanQuery.isBlank()) {
            return scoped
        }

        val tokens = cleanQuery.split(' ').filter { it.length >= 2 || it.all(Char::isDigit) }
        if (tokens.isEmpty()) {
            return scoped
        }

        return scoped
            .mapNotNull { article ->
                val score = scoreArticle(article, cleanQuery, tokens)
                if (score > 0) KnowledgeSearchResult(article, score) else null
            }
            .sortedWith(
                compareByDescending<KnowledgeSearchResult> { it.score }
                    .thenBy { if (it.article.id in favouriteIds) 0 else 1 }
                    .thenBy { it.article.title.lowercase(Locale.ROOT) }
            )
            .map { it.article }
    }

    private fun scoreArticle(
        article: KnowledgeArticle,
        cleanQuery: String,
        tokens: List<String>
    ): Int {
        val title = normalize(article.title)
        val summary = normalize(article.summary)
        val tagsText = article.tags.joinToString(" ") { normalize(it) }
        val category = normalize(article.category.label)
        val body = article.bodyPoints.joinToString(" ") { normalize(it) }

        var score = 0
        var matchedTokenCount = 0

        if (title.contains(cleanQuery)) score += 12
        if (tagsText.contains(cleanQuery)) score += 8
        if (summary.contains(cleanQuery)) score += 5
        if (body.contains(cleanQuery)) score += 2

        for (token in tokens) {
            var tokenMatched = false
            if (title.contains(token)) {
                score += 10
                tokenMatched = true
            }
            if (tagsText.contains(token)) {
                score += 6
                tokenMatched = true
            }
            if (category.contains(token)) {
                score += 4
                tokenMatched = true
            }
            if (summary.contains(token)) {
                score += 3
                tokenMatched = true
            }
            if (body.contains(token)) {
                score += 1
                tokenMatched = true
            }
            if (tokenMatched) matchedTokenCount++
        }

        // For multi-word queries, require at least half the tokens to match to avoid noisy hits.
        val minRequired = if (tokens.size >= 3) (tokens.size + 1) / 2 else 1
        return if (matchedTokenCount >= minRequired) score else 0
    }

    internal fun normalize(raw: String): String =
        raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
