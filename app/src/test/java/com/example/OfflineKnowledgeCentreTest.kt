package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.knowledge.KnowledgeArticle
import com.example.knowledge.KnowledgeCategory
import com.example.knowledge.KnowledgeSearchEngine
import com.example.knowledge.KnowledgeSourceType
import com.example.knowledge.OfflineKnowledgeLibrary
import com.example.knowledge.OfflineKnowledgeStore
import com.example.ui.knowledge.OfflineKnowledgeCentreContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.voice.VoiceCommand
import com.example.voice.VoiceCommandParser
import com.example.voice.VoiceParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class OfflineKnowledgeCentreTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun libraryCoversAllCategoriesWithHonestSourceLabels() {
        val articles = OfflineKnowledgeLibrary.articles
        assertTrue(articles.size >= 20)
        assertTrue(articles.any { it.category == KnowledgeCategory.AUTODECK_FEATURES })
        assertTrue(articles.any { it.category == KnowledgeCategory.VEHICLE_MAINTENANCE })
        assertTrue(articles.any { it.category == KnowledgeCategory.DASHBOARD_HELP })
        assertTrue(articles.any { it.category == KnowledgeCategory.EMERGENCY })

        assertTrue(articles.any { it.sourceType == KnowledgeSourceType.AUTODECK_VERIFIED })
        assertTrue(articles.any { it.sourceType == KnowledgeSourceType.VEHICLE_PROFILE_VERIFIED })
        assertTrue(articles.any { it.sourceType == KnowledgeSourceType.GENERAL_GUIDANCE })

        articles.forEach { art ->
            assertTrue("Missing sourceNote on ${art.id}", art.sourceNote.isNotBlank())
            assertTrue("Missing voiceSummary on ${art.id}", art.voiceSummary.isNotBlank())
            assertTrue("Missing bodyPoints on ${art.id}", art.bodyPoints.isNotEmpty())
        }
    }

    @Test
    fun localSearchEngineFiltersByQueryCategoryAndFavourites() {
        val all = OfflineKnowledgeLibrary.articles
        val hit112 = KnowledgeSearchEngine.filterAndRank(all, "112", KnowledgeCategory.ALL, emptySet())
        assertTrue(hit112.isNotEmpty())
        assertEquals("em_india_112", hit112.first().id)

        val oilHit = KnowledgeSearchEngine.filterAndRank(all, "engine oil", KnowledgeCategory.VEHICLE_MAINTENANCE, emptySet())
        assertTrue(oilHit.isNotEmpty())
        assertEquals("vm_engine_oil", oilHit.first().id)

        val favOnly = KnowledgeSearchEngine.filterAndRank(all, "", KnowledgeCategory.FAVOURITES, setOf("em_india_112", "ad_system_health"))
        assertEquals(2, favOnly.size)

        val noHit = KnowledgeSearchEngine.filterAndRank(all, "quantumwarpdrive", KnowledgeCategory.ALL, emptySet())
        assertTrue(noHit.isEmpty())
    }

    @Test
    fun localStorePersistsFavouritesRecentSearchesAndLastViewed() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = OfflineKnowledgeStore(context)

        val added = store.toggleFavourite("em_india_112")
        assertTrue("em_india_112" in added)
        val removed = store.toggleFavourite("em_india_112")
        assertFalse("em_india_112" in removed)

        store.recordRecentSearch("oil")
        store.recordRecentSearch("112")
        store.recordRecentSearch("OIL") // dedupes case-insensitively to front
        val recent = store.loadRecentSearches()
        assertEquals("OIL", recent.first())
        assertEquals(2, recent.size)

        store.saveLastViewedArticleId("ad_system_health")
        assertEquals("ad_system_health", store.loadLastViewedArticleId())
    }

    @Test
    fun cretaVoiceParserRecognizesKnowledgeCentrePhrases() {
        listOf("open knowledge centre", "open help", "car guide", "hey creta offline assistant").forEach { phrase ->
            val result = VoiceCommandParser.parse(listOf(phrase))
            assertTrue("Expected match for '$phrase'", result is VoiceParseResult.Matched)
            assertEquals(VoiceCommand.OpenKnowledgeCentre, (result as VoiceParseResult.Matched).command)
        }
    }

    @Test
    fun knowledgeCentreUiSearchesFiltersBookmarksAndInvokesVoiceAndLinks() {
        var readAloudArticle: KnowledgeArticle? = null
        var openedRoute: String? = null
        var cretaVoiceClicks = 0
        var favs = setOf<String>()

        composeRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.OBSIDIAN_COBALT) {
                Box(modifier = Modifier.size(1280.dp, 720.dp)) {
                    OfflineKnowledgeCentreContent(
                        allArticles = OfflineKnowledgeLibrary.articles,
                        favouriteIds = favs,
                        recentSearches = listOf("oil"),
                        onToggleFavourite = { id ->
                            favs = if (id in favs) favs - id else favs + id
                        },
                        onRecordSearch = {},
                        onClearRecentSearches = {},
                        onSelectArticle = {},
                        onReadAloud = { readAloudArticle = it },
                        onStopReading = {},
                        onOpenRelatedRoute = { openedRoute = it },
                        onOpenCretaVoice = { cretaVoiceClicks++ },
                        onBack = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("knowledge_centre_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("knowledge_offline_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("knowledge_offline_notice").assertIsDisplayed()

        // Search locally for "112"
        composeRule.onNodeWithTag("knowledge_search_input").performTextInput("112")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("knowledge_article_card_em_india_112").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("knowledge_detail_title")
            .assertIsDisplayed()
            .assertTextEquals("India Emergency Number: 112")
        composeRule.onNodeWithTag("knowledge_detail_source_banner").assertIsDisplayed()

        // Trigger Read Aloud, Favourite, Related Route, and Creta Voice
        composeRule.onNodeWithTag("knowledge_read_aloud_button").performClick()
        composeRule.onNodeWithTag("knowledge_detail_fav_button").performClick()
        composeRule.onNodeWithTag("knowledge_open_related_button").performClick()
        composeRule.onNodeWithTag("knowledge_voice_ask_button").performClick()
        composeRule.waitForIdle()

        assertEquals("em_india_112", readAloudArticle?.id)
        assertTrue("em_india_112" in favs)
        assertEquals("emergency_info", openedRoute)
        assertEquals(1, cretaVoiceClicks)
    }
}
