package com.example.ui.knowledge

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.knowledge.OfflineKnowledgeLibrary
import com.example.knowledge.OfflineKnowledgeStore
import com.example.startup.StartupVoiceAnnouncer

@Composable
fun OfflineKnowledgeCentreRoute(
    onOpenAutoDeckScreen: (String) -> Unit,
    onOpenCretaVoice: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val store = remember(context) { OfflineKnowledgeStore(context.applicationContext) }
    val voiceAnnouncer = remember(context) { StartupVoiceAnnouncer(context.applicationContext) }

    var favouriteIds by remember { mutableStateOf(store.loadFavourites()) }
    var recentSearches by remember { mutableStateOf(store.loadRecentSearches()) }
    val lastViewedId = remember { store.loadLastViewedArticleId() }
    var speakingArticleId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(voiceAnnouncer) {
        onDispose {
            voiceAnnouncer.stop()
            voiceAnnouncer.shutdown()
        }
    }

    OfflineKnowledgeCentreContent(
        allArticles = OfflineKnowledgeLibrary.articles,
        favouriteIds = favouriteIds,
        recentSearches = recentSearches,
        initialSelectedArticleId = lastViewedId,
        isSpeakingArticleId = speakingArticleId,
        onToggleFavourite = { id ->
            favouriteIds = store.toggleFavourite(id)
        },
        onRecordSearch = { query ->
            recentSearches = store.recordRecentSearch(query)
        },
        onClearRecentSearches = {
            recentSearches = store.clearRecentSearches()
        },
        onSelectArticle = { article ->
            store.saveLastViewedArticleId(article.id)
        },
        onReadAloud = { article ->
            speakingArticleId = article.id
            val spokenText = "${article.title}. ${article.voiceSummary}"
            runCatching {
                voiceAnnouncer.speak(
                    text = spokenText,
                    utteranceId = "knowledge_${article.id}",
                    volumeFraction = 1.0f,
                    onCompleted = {
                        if (speakingArticleId == article.id) {
                            speakingArticleId = null
                        }
                    }
                )
            }.onFailure {
                speakingArticleId = null
                Toast.makeText(context, "Voice readout unavailable on this head unit.", Toast.LENGTH_SHORT).show()
            }
        },
        onStopReading = {
            speakingArticleId = null
            voiceAnnouncer.stop()
        },
        onOpenRelatedRoute = onOpenAutoDeckScreen,
        onOpenCretaVoice = onOpenCretaVoice,
        onBack = onBack,
        modifier = modifier
    )
}
