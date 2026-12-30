package com.example.ui.knowledge

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.knowledge.KnowledgeArticle
import com.example.knowledge.KnowledgeCategory
import com.example.knowledge.KnowledgeSearchEngine
import com.example.knowledge.KnowledgeSourceType
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.components.OemPanelCard
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.AutoDeckPalette
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineKnowledgeCentreContent(
    allArticles: List<KnowledgeArticle>,
    favouriteIds: Set<String>,
    recentSearches: List<String>,
    initialSelectedArticleId: String? = null,
    isSpeakingArticleId: String? = null,
    onToggleFavourite: (String) -> Unit,
    onRecordSearch: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    onSelectArticle: (KnowledgeArticle) -> Unit,
    onReadAloud: (KnowledgeArticle) -> Unit,
    onStopReading: () -> Unit,
    onOpenRelatedRoute: (String) -> Unit,
    onOpenCretaVoice: (() -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current
    val focusManager = LocalFocusManager.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(KnowledgeCategory.ALL) }
    var selectedArticleId by remember {
        mutableStateOf(
            initialSelectedArticleId?.takeIf { id -> allArticles.any { it.id == id } }
                ?: allArticles.firstOrNull()?.id
        )
    }
    var compactShowDetail by remember { mutableStateOf(false) }

    val filteredArticles = remember(allArticles, searchQuery, selectedCategory, favouriteIds) {
        KnowledgeSearchEngine.filterAndRank(
            articles = allArticles,
            query = searchQuery,
            selectedCategory = selectedCategory,
            favouriteIds = favouriteIds
        )
    }

    val activeArticle = remember(selectedArticleId, filteredArticles, allArticles) {
        filteredArticles.firstOrNull { it.id == selectedArticleId }
            ?: filteredArticles.firstOrNull()
            ?: allArticles.firstOrNull { it.id == selectedArticleId }
    }

    BackHandler {
        if (compactShowDetail) {
            compactShowDetail = false
        } else {
            onStopReading()
            onBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("knowledge_centre_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.4f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
        ) {
            // Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    IconButton(
                        onClick = {
                            playUiClick()
                            if (compactShowDetail) {
                                compactShowDetail = false
                            } else {
                                onStopReading()
                                onBack()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(palette.buttonSurface.copy(alpha = 0.85f))
                            .border(1.dp, palette.borderSubtle, CircleShape)
                            .testTag("knowledge_back_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                            contentDescription = stringResource(R.string.cd_back),
                            tint = palette.iconPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.accent.copy(alpha = 0.16f))
                            .border(1.dp, palette.accent.copy(alpha = 0.42f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.document(filled = true),
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.knowledge_centre_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = palette.statusGreen.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, palette.statusGreen.copy(alpha = 0.48f)),
                                modifier = Modifier
                                    .semantics(mergeDescendants = true) {}
                                    .testTag("knowledge_offline_badge")
                            ) {
                                Text(
                                    text = stringResource(R.string.knowledge_centre_offline_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.statusGreen,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.knowledge_centre_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (onOpenCretaVoice != null) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onStopReading()
                            onOpenCretaVoice()
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("knowledge_voice_ask_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaVehicleMediaGlyphs.mic(filled = true),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.knowledge_centre_creta_voice), maxLines = 1)
                    }
                }
            }

            OemHorizontalAccentDivider(modifier = Modifier.padding(horizontal = 20.dp))

            // Search bar & Categories
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.knowledge_centre_search_hint),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.search(),
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        playUiClick()
                                        searchQuery = ""
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("knowledge_search_clear")
                                ) {
                                    Icon(
                                        imageVector = AutoDeckKiaNavGlyphs.close(),
                                        contentDescription = "Clear search",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                if (searchQuery.trim().length >= 2) {
                                    onRecordSearch(searchQuery.trim())
                                }
                                focusManager.clearFocus()
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.borderSubtle,
                            focusedContainerColor = palette.panelMid,
                            unfocusedContainerColor = palette.panelMid.copy(alpha = 0.85f),
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary,
                            focusedPlaceholderColor = palette.textSecondary,
                            unfocusedPlaceholderColor = palette.textSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("knowledge_search_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.panelElevated.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        modifier = Modifier.testTag("knowledge_result_count")
                    ) {
                        Text(
                            text = "${filteredArticles.size} articles",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(KnowledgeCategory.entries, key = { it.key }) { cat ->
                        val selected = selectedCategory == cat
                        val labelText = if (cat == KnowledgeCategory.FAVOURITES) {
                            "${cat.label} (${favouriteIds.size})"
                        } else {
                            cat.label
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                playUiClick()
                                selectedCategory = cat
                                compactShowDetail = false
                            },
                            label = { Text(labelText, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.accent,
                                containerColor = palette.panelMid.copy(alpha = 0.8f),
                                labelColor = palette.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = palette.borderSubtle,
                                selectedBorderColor = palette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("knowledge_category_${cat.key}")
                        )
                    }
                }

                if (searchQuery.isBlank() && recentSearches.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.knowledge_centre_recent_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary,
                            modifier = Modifier.align(Alignment.CenterVertically).padding(end = 4.dp)
                        )
                        recentSearches.forEach { term ->
                            Surface(
                                onClick = {
                                    playUiClick()
                                    searchQuery = term
                                },
                                shape = RoundedCornerShape(50),
                                color = palette.panelElevated.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, palette.borderSubtle),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = term,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        TextButton(
                            onClick = {
                                playUiClick()
                                onClearRecentSearches()
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = stringResource(R.string.knowledge_centre_clear),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            // Adaptive List-Detail Body
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val isWide = maxWidth >= 780.dp
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        KnowledgeArticleListPane(
                            articles = filteredArticles,
                            selectedArticleId = activeArticle?.id,
                            favouriteIds = favouriteIds,
                            selectedCategory = selectedCategory,
                            searchQuery = searchQuery,
                            palette = palette,
                            onSelectArticle = { article ->
                                if (searchQuery.trim().length >= 2) {
                                    onRecordSearch(searchQuery.trim())
                                }
                                selectedArticleId = article.id
                                onSelectArticle(article)
                            },
                            onToggleFavourite = onToggleFavourite,
                            modifier = Modifier
                                .weight(0.43f)
                                .fillMaxHeight()
                        )

                        KnowledgeArticleDetailPane(
                            article = activeArticle,
                            isFavourite = activeArticle?.id in favouriteIds,
                            isSpeaking = activeArticle != null && isSpeakingArticleId == activeArticle.id,
                            palette = palette,
                            onToggleFavourite = { id -> onToggleFavourite(id) },
                            onReadAloud = onReadAloud,
                            onStopReading = onStopReading,
                            onOpenRelatedRoute = onOpenRelatedRoute,
                            modifier = Modifier
                                .weight(0.57f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    if (compactShowDetail && activeArticle != null) {
                        KnowledgeArticleDetailPane(
                            article = activeArticle,
                            isFavourite = activeArticle.id in favouriteIds,
                            isSpeaking = isSpeakingArticleId == activeArticle.id,
                            palette = palette,
                            onToggleFavourite = { id -> onToggleFavourite(id) },
                            onReadAloud = onReadAloud,
                            onStopReading = onStopReading,
                            onOpenRelatedRoute = onOpenRelatedRoute,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    } else {
                        KnowledgeArticleListPane(
                            articles = filteredArticles,
                            selectedArticleId = activeArticle?.id,
                            favouriteIds = favouriteIds,
                            selectedCategory = selectedCategory,
                            searchQuery = searchQuery,
                            palette = palette,
                            onSelectArticle = { article ->
                                if (searchQuery.trim().length >= 2) {
                                    onRecordSearch(searchQuery.trim())
                                }
                                selectedArticleId = article.id
                                compactShowDetail = true
                                onSelectArticle(article)
                            },
                            onToggleFavourite = onToggleFavourite,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Honest Offline Footer Notice
            Surface(
                color = palette.panelMid.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("knowledge_offline_notice")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.info(),
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.knowledge_centre_offline_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun KnowledgeArticleListPane(
    articles: List<KnowledgeArticle>,
    selectedArticleId: String?,
    favouriteIds: Set<String>,
    selectedCategory: KnowledgeCategory,
    searchQuery: String,
    palette: AutoDeckPalette,
    onSelectArticle: (KnowledgeArticle) -> Unit,
    onToggleFavourite: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val playUiClick = LocalUiSoundFeedback.current

    if (articles.isEmpty()) {
        OemPanelCard(cornerRadius = 16.dp, modifier = modifier) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
                    .testTag("knowledge_empty_state")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (selectedCategory == KnowledgeCategory.FAVOURITES) {
                            AutoDeckKiaNavGlyphs.star(filled = false)
                        } else {
                            AutoDeckKiaNavGlyphs.search()
                        },
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = when {
                            selectedCategory == KnowledgeCategory.FAVOURITES && searchQuery.isBlank() ->
                                stringResource(R.string.knowledge_centre_no_favourites)
                            else ->
                                stringResource(R.string.knowledge_centre_no_results, searchQuery)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 10.dp),
        modifier = modifier.testTag("knowledge_article_list")
    ) {
        items(articles, key = { it.id }) { article ->
            val isSelected = article.id == selectedArticleId
            val isFav = article.id in favouriteIds
            val sourceColor = sourceBadgeColor(article.sourceType, palette)

            Surface(
                onClick = {
                    playUiClick()
                    onSelectArticle(article)
                },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) palette.accentContainer.copy(alpha = 0.55f) else palette.panelTop,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) palette.accent else palette.borderSubtle
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("knowledge_article_card_${article.id}")
            ) {
                Row(
                    modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = sourceColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, sourceColor.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = article.sourceType.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = sourceColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = article.category.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1
                            )
                        }

                        Text(
                            text = article.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = article.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            playUiClick()
                            onToggleFavourite(article.id)
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("knowledge_fav_toggle_${article.id}")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.star(filled = isFav),
                            contentDescription = if (isFav) "Remove favourite" else "Save favourite",
                            tint = if (isFav) palette.warningAmber else palette.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnowledgeArticleDetailPane(
    article: KnowledgeArticle?,
    isFavourite: Boolean,
    isSpeaking: Boolean,
    palette: AutoDeckPalette,
    onToggleFavourite: (String) -> Unit,
    onReadAloud: (KnowledgeArticle) -> Unit,
    onStopReading: () -> Unit,
    onOpenRelatedRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val playUiClick = LocalUiSoundFeedback.current

    if (article == null) {
        OemPanelCard(cornerRadius = 18.dp, modifier = modifier) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                Text(
                    text = stringResource(R.string.knowledge_centre_pick_article),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }
        return
    }

    val sourceColor = sourceBadgeColor(article.sourceType, palette)

    OemPanelCard(
        cornerRadius = 18.dp,
        modifier = modifier.testTag("knowledge_detail_pane")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Source Verification Banner
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = sourceColor.copy(alpha = 0.13f),
                border = BorderStroke(1.dp, sourceColor.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("knowledge_detail_source_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when (article.sourceType) {
                            KnowledgeSourceType.AUTODECK_VERIFIED -> AutoDeckKiaNavGlyphs.checkCircle(filled = true)
                            KnowledgeSourceType.VEHICLE_PROFILE_VERIFIED -> AutoDeckKiaNavGlyphs.shield(filled = true)
                            KnowledgeSourceType.GENERAL_GUIDANCE -> AutoDeckKiaNavGlyphs.info(filled = true)
                        },
                        contentDescription = null,
                        tint = sourceColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = article.sourceType.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = sourceColor
                        )
                        Text(
                            text = article.sourceNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = article.category.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent
                )
                Text(
                    text = article.title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.textPrimary,
                    modifier = Modifier.testTag("knowledge_detail_title")
                )
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textSecondary
                )
            }

            // Action Buttons (Read Aloud with Creta Voice, Save Favourite, Open Feature)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        playUiClick()
                        if (isSpeaking) onStopReading() else onReadAloud(article)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSpeaking) palette.errorCoral else palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("knowledge_read_aloud_button")
                ) {
                    Icon(
                        imageVector = if (isSpeaking) {
                            AutoDeckKiaNavGlyphs.close()
                        } else {
                            AutoDeckKiaVehicleMediaGlyphs.volume()
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isSpeaking) {
                            stringResource(R.string.knowledge_centre_stop_reading)
                        } else {
                            stringResource(R.string.knowledge_centre_read_aloud)
                        },
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = {
                        playUiClick()
                        onToggleFavourite(article.id)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isFavourite) palette.warningAmber else palette.borderSubtle
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (isFavourite) palette.warningAmber else palette.textPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("knowledge_detail_fav_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.star(filled = isFavourite),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isFavourite) {
                            stringResource(R.string.knowledge_centre_saved)
                        } else {
                            stringResource(R.string.knowledge_centre_save_favourite)
                        },
                        maxLines = 1
                    )
                }

                if (!article.relatedRoute.isNullOrBlank() && !article.relatedRouteLabel.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = {
                            playUiClick()
                            onOpenRelatedRoute(article.relatedRoute)
                        },
                        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accent),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("knowledge_open_related_button")
                    ) {
                        Icon(
                            imageVector = AutoDeckKiaNavGlyphs.externalOpen(),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(article.relatedRouteLabel, maxLines = 1)
                    }
                }
            }

            HorizontalDivider(color = palette.borderSubtle.copy(alpha = 0.6f))

            // Body Steps
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                article.bodyPoints.forEachIndexed { idx, point ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.panelElevated.copy(alpha = 0.52f),
                        border = BorderStroke(1.dp, palette.borderSubtle.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = palette.accent.copy(alpha = 0.16f),
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = palette.accent
                                    )
                                }
                            }
                            Text(
                                text = point,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun sourceBadgeColor(sourceType: KnowledgeSourceType, palette: AutoDeckPalette): Color =
    when (sourceType) {
        KnowledgeSourceType.AUTODECK_VERIFIED -> palette.statusGreen
        KnowledgeSourceType.VEHICLE_PROFILE_VERIFIED -> palette.accent
        KnowledgeSourceType.GENERAL_GUIDANCE -> palette.warningAmber
    }
