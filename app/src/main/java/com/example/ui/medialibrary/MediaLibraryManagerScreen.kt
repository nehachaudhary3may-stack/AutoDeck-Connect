package com.example.ui.medialibrary

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.medialibrary.MediaLibraryController
import com.example.medialibrary.MediaLibraryFilterAndSorter
import com.example.medialibrary.MediaLibrarySourceFilter
import com.example.medialibrary.MediaLibraryTab
import com.example.medialibrary.MediaLibraryUiState
import com.example.medialibrary.MediaPlaylist
import com.example.medialibrary.MediaSortOption
import com.example.music.UsbAudioTrack
import com.example.system.LocalUiSoundFeedback
import com.example.ui.components.OemHorizontalAccentDivider
import com.example.ui.icons.AutoDeckKiaNavGlyphs
import com.example.ui.icons.AutoDeckKiaVehicleMediaGlyphs
import com.example.ui.theme.LocalAutoDeckTheme
import com.example.ui.theme.ThemeDecorativeBackground
import com.example.video.VideoLibraryItem
import java.util.Locale

@Composable
fun MediaLibraryManagerScreen(
    onPlayTracks: (track: UsbAudioTrack, queue: List<UsbAudioTrack>) -> Unit,
    onPlayVideo: (VideoLibraryItem) -> Unit,
    onOpenMusicPlayer: () -> Unit,
    onOpenVideoPlayer: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller = remember(context) { MediaLibraryController(context) }
    val state by controller.uiState.collectAsStateWithLifecycle()

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val uri = res.data?.data
        if (uri != null) {
            controller.onMediaFolderTreeSelected(uri)
        }
    }

    DisposableEffect(lifecycleOwner, controller) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> controller.start()
                Lifecycle.Event.ON_PAUSE -> controller.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            controller.start()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.destroy()
        }
    }

    MediaLibraryManagerContent(
        state = state,
        onBack = onBack,
        onOpenMusicPlayer = onOpenMusicPlayer,
        onOpenVideoPlayer = onOpenVideoPlayer,
        onAddFolder = { folderPickerLauncher.launch(controller.createGenericFolderPickerIntent()) },
        onConnectVolume = { volId -> folderPickerLauncher.launch(controller.createVolumeAccessIntent(volId)) },
        onRefresh = { controller.refreshLibrary("Refreshing local & USB media…") },
        onSelectTab = { controller.selectTab(it) },
        onSetSourceFilter = { controller.setSourceFilter(it) },
        onSetSortOption = { controller.setSortOption(it) },
        onSearchQueryChange = { controller.setSearchQuery(it) },
        onSelectArtist = { controller.selectArtist(it) },
        onSelectAlbum = { controller.selectAlbum(it) },
        onSelectFolder = { controller.selectFolder(it) },
        onSelectPlaylist = { controller.selectPlaylist(it) },
        onPlayTracks = onPlayTracks,
        onPlayVideo = onPlayVideo,
        onToggleFavourite = { controller.toggleFavourite(it) },
        onCreatePlaylist = { name, uris -> controller.createPlaylist(name, uris) },
        onRenamePlaylist = { id, newName -> controller.renamePlaylist(id, newName) },
        onDeletePlaylist = { id -> controller.deletePlaylist(id) },
        onAddTracksToPlaylist = { id, uris -> controller.addTracksToPlaylist(id, uris) },
        onRemoveTrackFromPlaylist = { id, uri -> controller.removeTrackFromPlaylist(id, uri) },
        onMoveTrackInPlaylist = { id, uri, delta -> controller.moveTrackInPlaylist(id, uri, delta) },
        onDismissNotice = { controller.dismissNotice() },
        modifier = modifier
    )
}

@Composable
fun MediaLibraryManagerContent(
    state: MediaLibraryUiState,
    onBack: () -> Unit,
    onOpenMusicPlayer: () -> Unit,
    onOpenVideoPlayer: () -> Unit,
    onAddFolder: () -> Unit,
    onConnectVolume: (String) -> Unit,
    onRefresh: () -> Unit,
    onSelectTab: (MediaLibraryTab) -> Unit,
    onSetSourceFilter: (MediaLibrarySourceFilter) -> Unit,
    onSetSortOption: (MediaSortOption) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectArtist: (String?) -> Unit,
    onSelectAlbum: (String?) -> Unit,
    onSelectFolder: (String?) -> Unit,
    onSelectPlaylist: (String?) -> Unit,
    onPlayTracks: (track: UsbAudioTrack, queue: List<UsbAudioTrack>) -> Unit,
    onPlayVideo: (VideoLibraryItem) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onCreatePlaylist: (name: String, initialTrackUris: List<String>) -> Unit,
    onRenamePlaylist: (playlistId: String, newName: String) -> Unit,
    onDeletePlaylist: (playlistId: String) -> Unit,
    onAddTracksToPlaylist: (playlistId: String, trackUris: List<String>) -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: String, trackUri: String) -> Unit,
    onMoveTrackInPlaylist: (playlistId: String, trackUri: String, delta: Int) -> Unit,
    onDismissNotice: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAutoDeckTheme.current
    val playUiClick = LocalUiSoundFeedback.current

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<MediaPlaylist?>(null) }
    var deletingPlaylist by remember { mutableStateOf<MediaPlaylist?>(null) }
    var addToPlaylistTrack by remember { mutableStateOf<UsbAudioTrack?>(null) }
    var addSongsToPlaylist by remember { mutableStateOf<MediaPlaylist?>(null) }

    val inDrillDown = state.selectedArtistKey != null ||
        state.selectedAlbumKey != null ||
        state.selectedFolderKey != null ||
        state.selectedPlaylistId != null

    val handleBack: () -> Unit = {
        when {
            state.selectedArtistKey != null -> onSelectArtist(null)
            state.selectedAlbumKey != null -> onSelectAlbum(null)
            state.selectedFolderKey != null -> onSelectFolder(null)
            state.selectedPlaylistId != null -> onSelectPlaylist(null)
            else -> onBack()
        }
    }

    BackHandler(onBack = handleBack)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundBottom)))
            .testTag("media_library_manager_screen")
    ) {
        ThemeDecorativeBackground(palette = palette, intensity = 0.65f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { playUiClick(); handleBack() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("media_lib_back_button")
                ) {
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.arrowBack(),
                        contentDescription = stringResource(R.string.cd_back),
                        tint = palette.iconPrimary
                    )
                }
                Icon(
                    imageVector = AutoDeckKiaNavGlyphs.layers(filled = true),
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.media_lib_title),
                    color = palette.textPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { playUiClick(); onOpenMusicPlayer() },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("media_lib_open_music_player_button")
                    ) {
                        Icon(AutoDeckKiaVehicleMediaGlyphs.musicNote(filled = true), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.media_lib_music_player_short), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { playUiClick(); onOpenVideoPlayer() },
                        border = BorderStroke(1.dp, palette.borderSubtle),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("media_lib_open_video_player_button")
                    ) {
                        Icon(AutoDeckKiaVehicleMediaGlyphs.video(filled = true), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.media_lib_video_player_short), maxLines = 1)
                    }
                    Button(
                        onClick = { playUiClick(); onAddFolder() },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("media_lib_add_folder_button")
                    ) {
                        Icon(AutoDeckKiaVehicleMediaGlyphs.usb(), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(stringResource(R.string.media_lib_add_folder_usb), maxLines = 1)
                    }
                    IconButton(
                        onClick = { playUiClick(); onRefresh() },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("media_lib_refresh_button")
                    ) {
                        if (state.isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                        } else {
                            Icon(
                                imageVector = AutoDeckKiaNavGlyphs.refresh(),
                                contentDescription = stringResource(R.string.media_lib_rescan_cta),
                                tint = palette.iconPrimary
                            )
                        }
                    }
                }
            }

            OemHorizontalAccentDivider()

            // Search + Source filter + Connect unlinked USB drives
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.media_lib_search_hint), maxLines = 1) },
                    leadingIcon = { Icon(AutoDeckKiaNavGlyphs.search(), contentDescription = null, tint = palette.iconSubtle) },
                    trailingIcon = if (state.searchQuery.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = AutoDeckKiaNavGlyphs.close(),
                                    contentDescription = stringResource(R.string.media_lib_clear_search),
                                    tint = palette.iconSubtle
                                )
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.panelMid,
                        unfocusedContainerColor = palette.panelMid,
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("media_lib_search_input")
                )

                MediaLibrarySourceFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.sourceFilter == filter,
                        onClick = { playUiClick(); onSetSourceFilter(filter) },
                        label = { Text(filter.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentContainer,
                            selectedLabelColor = palette.accent
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("media_lib_source_${filter.key}")
                    )
                }

                state.detectedVolumes
                    .filter { it.isRemovableUsb && it.isMounted && !it.isAlreadyLinked }
                    .forEach { dev ->
                        OutlinedButton(
                            onClick = { playUiClick(); onConnectVolume(dev.id) },
                            border = BorderStroke(1.dp, palette.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("media_lib_connect_usb_${dev.id}")
                        ) {
                            Icon(AutoDeckKiaVehicleMediaGlyphs.usb(), contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Connect ${dev.label}", maxLines = 1, color = palette.accent)
                        }
                    }
            }

            // Summary pills + offline indicator
            MediaLibrarySummaryStrip(state = state)

            // Tabs + Sort strip
            if (!inDrillDown) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MediaLibraryTab.entries.forEach { tab ->
                        FilterChip(
                            selected = state.activeTab == tab,
                            onClick = { playUiClick(); onSelectTab(tab) },
                            label = { Text(tab.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accent,
                                selectedLabelColor = palette.backgroundTop
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("media_lib_tab_${tab.key}")
                        )
                    }

                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = AutoDeckKiaNavGlyphs.sort(),
                        contentDescription = null,
                        tint = palette.iconSubtle,
                        modifier = Modifier.size(18.dp)
                    )
                    MediaSortOption.entries.forEach { option ->
                        FilterChip(
                            selected = state.sortOption == option,
                            onClick = { playUiClick(); onSetSortOption(option) },
                            label = { Text(option.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.accentContainer,
                                selectedLabelColor = palette.accent
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("media_lib_sort_${option.key}")
                        )
                    }
                }
            }

            // Notice / Error Banner
            val bannerText = state.errorMessage ?: state.statusNotice
            if (bannerText != null) {
                val isErr = state.errorMessage != null
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isErr) palette.warningAmber.copy(alpha = 0.16f) else palette.accentContainer,
                    border = BorderStroke(1.dp, if (isErr) palette.warningAmber else palette.accent.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (isErr) "media_lib_error_banner" else "media_lib_notice_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = bannerText,
                            color = palette.textPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onDismissNotice,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(stringResource(R.string.gallery_dismiss_banner), color = palette.accent)
                        }
                    }
                }
            }

            // Main Content
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.selectedPlaylistId != null -> {
                        val playlist = state.activePlaylist
                        if (playlist != null) {
                            val tracks = state.tracksForPlaylist(playlist)
                            val missingCount = state.missingTrackCountForPlaylist(playlist)
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = playlist.name,
                                        color = palette.textPrimary,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Button(
                                        onClick = { if (tracks.isNotEmpty()) onPlayTracks(tracks.first(), tracks) },
                                        enabled = tracks.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("media_lib_playlist_detail_play_all")
                                    ) {
                                        Icon(AutoDeckKiaVehicleMediaGlyphs.play(filled = true), contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Play All")
                                    }
                                    OutlinedButton(
                                        onClick = { addSongsToPlaylist = playlist },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("media_lib_playlist_add_songs_button")
                                    ) {
                                        Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Add Songs")
                                    }
                                }
                                if (missingCount > 0) {
                                    Text(
                                        text = "$missingCount track(s) in this playlist are currently offline or on a disconnected USB drive.",
                                        color = palette.warningAmber,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                if (tracks.isEmpty()) {
                                    MediaLibraryEmptyCard(
                                        title = stringResource(R.string.media_lib_playlist_empty_title),
                                        description = stringResource(R.string.media_lib_playlist_empty_desc),
                                        onAddFolder = onAddFolder,
                                        onScanNow = onRefresh
                                    )
                                } else {
                                    LazyColumn(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 16.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        itemsIndexed(tracks, key = { _, t -> t.uriString }) { idx, track ->
                                            MediaSongRowCard(
                                                track = track,
                                                isFavourite = track.uriString in state.favouriteUris,
                                                onPlay = { onPlayTracks(track, tracks) },
                                                onToggleFavourite = { onToggleFavourite(track.uriString) },
                                                onAddToPlaylist = {},
                                                showReorderControls = true,
                                                canMoveUp = idx > 0,
                                                canMoveDown = idx < tracks.lastIndex,
                                                onMoveUp = { onMoveTrackInPlaylist(playlist.id, track.uriString, -1) },
                                                onMoveDown = { onMoveTrackInPlaylist(playlist.id, track.uriString, 1) },
                                                onRemoveFromPlaylist = { onRemoveTrackFromPlaylist(playlist.id, track.uriString) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    state.selectedArtistKey != null -> {
                        val artistTracks = remember(state.filteredSongs, state.selectedArtistKey) {
                            state.filteredSongs.filter { it.artist.lowercase(Locale.ROOT) == state.selectedArtistKey }
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Text(
                                    text = artistTracks.firstOrNull()?.artist ?: "Artist",
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            items(artistTracks, key = { it.uriString }) { track ->
                                MediaSongRowCard(
                                    track = track,
                                    isFavourite = track.uriString in state.favouriteUris,
                                    onPlay = { onPlayTracks(track, artistTracks) },
                                    onToggleFavourite = { onToggleFavourite(track.uriString) },
                                    onAddToPlaylist = { addToPlaylistTrack = track }
                                )
                            }
                        }
                    }

                    state.selectedAlbumKey != null -> {
                        val albumTracks = remember(state.filteredSongs, state.selectedAlbumKey) {
                            state.filteredSongs.filter { it.album.lowercase(Locale.ROOT) == state.selectedAlbumKey }
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Text(
                                    text = albumTracks.firstOrNull()?.album ?: "Album",
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            items(albumTracks, key = { it.uriString }) { track ->
                                MediaSongRowCard(
                                    track = track,
                                    isFavourite = track.uriString in state.favouriteUris,
                                    onPlay = { onPlayTracks(track, albumTracks) },
                                    onToggleFavourite = { onToggleFavourite(track.uriString) },
                                    onAddToPlaylist = { addToPlaylistTrack = track }
                                )
                            }
                        }
                    }

                    state.selectedFolderKey != null -> {
                        val folderKey = state.selectedFolderKey
                        val folderSongs = remember(state.filteredSongs, folderKey) {
                            MediaLibraryFilterAndSorter.songsInFolder(state.filteredSongs, folderKey)
                        }
                        val folderVideos = remember(state.filteredVideos, folderKey) {
                            MediaLibraryFilterAndSorter.videosInFolder(state.filteredVideos, folderKey)
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Text(
                                    text = folderSongs.firstOrNull()?.folderName ?: folderVideos.firstOrNull()?.folderName ?: "Folder",
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            items(folderSongs, key = { "a_${it.uriString}" }) { track ->
                                MediaSongRowCard(
                                    track = track,
                                    isFavourite = track.uriString in state.favouriteUris,
                                    onPlay = { onPlayTracks(track, folderSongs) },
                                    onToggleFavourite = { onToggleFavourite(track.uriString) },
                                    onAddToPlaylist = { addToPlaylistTrack = track }
                                )
                            }
                            items(folderVideos, key = { "v_${it.uriString}" }) { video ->
                                MediaVideoRowCard(video = video, onPlayVideo = { onPlayVideo(video) })
                            }
                        }
                    }

                    state.activeTab == MediaLibraryTab.SONGS -> {
                        val songs = state.filteredSongs
                        if (songs.isEmpty()) {
                            MediaLibraryEmptyCard(
                                title = stringResource(R.string.media_lib_empty_songs_title),
                                description = stringResource(R.string.media_lib_empty_desc),
                                onAddFolder = onAddFolder,
                                onScanNow = onRefresh
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("media_lib_songs_list")
                            ) {
                                items(songs, key = { it.uriString }) { track ->
                                    MediaSongRowCard(
                                        track = track,
                                        isFavourite = track.uriString in state.favouriteUris,
                                        onPlay = { onPlayTracks(track, songs) },
                                        onToggleFavourite = { onToggleFavourite(track.uriString) },
                                        onAddToPlaylist = { addToPlaylistTrack = track }
                                    )
                                }
                            }
                        }
                    }

                    state.activeTab == MediaLibraryTab.ARTISTS -> {
                        val artists = state.artists
                        if (artists.isEmpty()) {
                            MediaLibraryEmptyCard(
                                title = stringResource(R.string.media_lib_empty_songs_title),
                                description = stringResource(R.string.media_lib_empty_desc),
                                onAddFolder = onAddFolder,
                                onScanNow = onRefresh
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(artists, key = { it.artistKey }) { artist ->
                                    MediaArtistCard(artist = artist, onClick = { onSelectArtist(artist.artistKey) })
                                }
                            }
                        }
                    }

                    state.activeTab == MediaLibraryTab.ALBUMS -> {
                        val albums = state.albums
                        if (albums.isEmpty()) {
                            MediaLibraryEmptyCard(
                                title = stringResource(R.string.media_lib_empty_songs_title),
                                description = stringResource(R.string.media_lib_empty_desc),
                                onAddFolder = onAddFolder,
                                onScanNow = onRefresh
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(albums, key = { it.albumKey }) { album ->
                                    MediaAlbumCard(album = album, onClick = { onSelectAlbum(album.albumKey) })
                                }
                            }
                        }
                    }

                    state.activeTab == MediaLibraryTab.FOLDERS -> {
                        val folders = state.folders
                        if (folders.isEmpty()) {
                            MediaLibraryEmptyCard(
                                title = stringResource(R.string.media_lib_empty_folders_title),
                                description = stringResource(R.string.media_lib_empty_desc),
                                onAddFolder = onAddFolder,
                                onScanNow = onRefresh
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(folders, key = { it.folderKey }) { folder ->
                                    MediaFolderCard(folder = folder, onClick = { onSelectFolder(folder.folderKey) })
                                }
                            }
                        }
                    }

                    state.activeTab == MediaLibraryTab.VIDEOS -> {
                        val videos = state.filteredVideos
                        if (videos.isEmpty()) {
                            MediaLibraryEmptyCard(
                                title = stringResource(R.string.media_lib_empty_videos_title),
                                description = stringResource(R.string.media_lib_empty_desc),
                                onAddFolder = onAddFolder,
                                onScanNow = onRefresh
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("media_lib_videos_list")
                            ) {
                                items(videos, key = { it.uriString }) { video ->
                                    MediaVideoRowCard(video = video, onPlayVideo = { onPlayVideo(video) })
                                }
                            }
                        }
                    }

                    state.activeTab == MediaLibraryTab.PLAYLISTS -> {
                        val playlists = state.filteredPlaylists
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.media_lib_playlists_header),
                                    color = palette.textPrimary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Button(
                                    onClick = { playUiClick(); showCreatePlaylistDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("media_lib_create_playlist_button")
                                ) {
                                    Icon(AutoDeckKiaNavGlyphs.add(), contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.media_lib_new_playlist_cta))
                                }
                            }

                            if (playlists.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = palette.panelMid,
                                    border = BorderStroke(1.dp, palette.borderSubtle),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("media_lib_playlists_empty")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.media_lib_no_playlists_title),
                                            color = palette.textPrimary,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        Text(
                                            text = stringResource(R.string.media_lib_no_playlists_desc),
                                            color = palette.textSecondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 16.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(playlists, key = { it.id }) { pl ->
                                        val playable = state.tracksForPlaylist(pl)
                                        val missing = state.missingTrackCountForPlaylist(pl)
                                        MediaPlaylistCard(
                                            playlist = pl,
                                            availableCount = playable.size,
                                            missingCount = missing,
                                            onOpen = { onSelectPlaylist(pl.id) },
                                            onPlayAll = { if (playable.isNotEmpty()) onPlayTracks(playable.first(), playable) },
                                            onRename = { renamingPlaylist = pl },
                                            onDelete = { deletingPlaylist = pl }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dialogs
        if (showCreatePlaylistDialog) {
            PlaylistEditorDialog(
                title = stringResource(R.string.media_lib_new_playlist_cta),
                initialName = "",
                confirmLabel = stringResource(R.string.media_lib_create_cta),
                onDismiss = { showCreatePlaylistDialog = false },
                onConfirm = { name ->
                    onCreatePlaylist(name, emptyList())
                    showCreatePlaylistDialog = false
                }
            )
        }

        val editTarget = renamingPlaylist
        if (editTarget != null) {
            PlaylistEditorDialog(
                title = stringResource(R.string.media_lib_rename_playlist),
                initialName = editTarget.name,
                confirmLabel = stringResource(R.string.vehicle_care_save_cta),
                onDismiss = { renamingPlaylist = null },
                onConfirm = { newName ->
                    onRenamePlaylist(editTarget.id, newName)
                    renamingPlaylist = null
                }
            )
        }

        val deleteTarget = deletingPlaylist
        if (deleteTarget != null) {
            DeletePlaylistConfirmDialog(
                playlist = deleteTarget,
                onDismiss = { deletingPlaylist = null },
                onConfirm = {
                    onDeletePlaylist(deleteTarget.id)
                    deletingPlaylist = null
                }
            )
        }

        val trackToAdd = addToPlaylistTrack
        if (trackToAdd != null) {
            AddToPlaylistDialog(
                track = trackToAdd,
                playlists = state.playlists,
                onAddToPlaylist = onAddTracksToPlaylist.let { addFn ->
                    { plId, uri -> addFn(plId, listOf(uri)) }
                },
                onCreateNewWithTrack = { name, uri -> onCreatePlaylist(name, listOf(uri)) },
                onDismiss = { addToPlaylistTrack = null }
            )
        }

        val songsTargetPlaylist = addSongsToPlaylist
        if (songsTargetPlaylist != null) {
            AddTracksToPlaylistDialog(
                playlist = songsTargetPlaylist,
                allTracks = state.audioTracks,
                onConfirmAdd = { uris -> onAddTracksToPlaylist(songsTargetPlaylist.id, uris) },
                onDismiss = { addSongsToPlaylist = null }
            )
        }
    }
}
