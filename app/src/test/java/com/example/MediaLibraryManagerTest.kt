package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.medialibrary.MediaLibraryDeduplicator
import com.example.medialibrary.MediaLibraryFilterAndSorter
import com.example.medialibrary.MediaLibraryIndexSnapshot
import com.example.medialibrary.MediaLibraryPlaylistOps
import com.example.medialibrary.MediaLibrarySourceFilter
import com.example.medialibrary.MediaLibraryStore
import com.example.medialibrary.MediaLibraryTab
import com.example.medialibrary.MediaLibraryUiState
import com.example.medialibrary.MediaPlaylist
import com.example.medialibrary.MediaSortOption
import com.example.music.MusicSourceOrigin
import com.example.music.UsbAudioTrack
import com.example.ui.medialibrary.MediaLibraryManagerContent
import com.example.ui.theme.AutoDeckTheme
import com.example.ui.theme.AutoDeckThemeId
import com.example.video.VideoLibraryItem
import com.example.video.VideoSourceOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class MediaLibraryManagerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val trackA = UsbAudioTrack(
        uriString = "content://usb/a",
        title = "Sunset Drive",
        artist = "Midnight Band",
        album = "Coastline",
        displayName = "sunset_drive.mp3",
        folderKey = "usb::Roadtrip",
        folderName = "Roadtrip",
        rootTreeUri = "content://usb/tree",
        origin = MusicSourceOrigin.USB_DRIVE,
        mimeType = "audio/mpeg",
        durationMs = 210_000L,
        sizeBytes = 6_400_000L,
        lastModifiedMs = 1_750_000_000_000L
    )

    private val trackB = UsbAudioTrack(
        uriString = "content://local/b",
        title = "Aurora Skies",
        artist = "Nova",
        album = "Altitude",
        displayName = "aurora.flac",
        folderKey = "local::Music",
        folderName = "Music",
        rootTreeUri = null,
        origin = MusicSourceOrigin.INTERNAL_STORAGE,
        mimeType = "audio/flac",
        durationMs = 310_000L,
        sizeBytes = 28_000_000L,
        lastModifiedMs = 1_700_000_000_000L
    )

    private val videoA = VideoLibraryItem(
        uriString = "content://usb/v1",
        displayName = "creta_highway.mp4",
        folderKey = "usb::Roadtrip",
        folderName = "Roadtrip",
        rootTreeUri = "content://usb/tree",
        origin = VideoSourceOrigin.USB_DRIVE,
        mimeType = "video/mp4",
        sizeBytes = 84_000_000L,
        durationMs = 95_000L,
        resumePositionMs = 12_000L,
        lastModifiedMs = 1_760_000_000_000L
    )

    @Test
    fun deduplicator_removesUriAndFingerprintDuplicatesAndExcludesDemoTracks() {
        val dupByFingerprint = trackA.copy(
            uriString = "content://mediastore/sunset_copy",
            origin = MusicSourceOrigin.INTERNAL_STORAGE,
            rootTreeUri = null
        )
        val dupByUri = trackB.copy()
        val demoTrack = trackA.copy(
            uriString = "content://demo/1",
            origin = MusicSourceOrigin.DEMO_TEST
        )

        val audioResult = MediaLibraryDeduplicator.deduplicateAudio(
            listOf(dupByFingerprint, trackA, trackB, dupByUri, demoTrack)
        )
        assertEquals(2, audioResult.items.size)
        assertEquals(2, audioResult.duplicatesRemoved)
        // Preferred USB copy kept
        assertEquals("content://usb/a", audioResult.items.first { it.displayName == "sunset_drive.mp3" }.uriString)

        val dupVideo = videoA.copy(uriString = "content://local/v_dup", origin = VideoSourceOrigin.INTERNAL_STORAGE, rootTreeUri = null)
        val videoResult = MediaLibraryDeduplicator.deduplicateVideos(listOf(dupVideo, videoA))
        assertEquals(1, videoResult.items.size)
        assertEquals(1, videoResult.duplicatesRemoved)
        assertEquals("content://usb/v1", videoResult.items.first().uriString)
    }

    @Test
    fun filterAndSorter_supportsSearchSourceAndAllSortModes() {
        val songs = listOf(trackA, trackB)
        assertEquals(
            listOf("Aurora Skies", "Sunset Drive"),
            MediaLibraryFilterAndSorter.filterAndSortSongs(songs, MediaLibrarySourceFilter.ALL, "", MediaSortOption.TITLE_ASC).map { it.title }
        )
        assertEquals(
            listOf("Sunset Drive", "Aurora Skies"),
            MediaLibraryFilterAndSorter.filterAndSortSongs(songs, MediaLibrarySourceFilter.ALL, "", MediaSortOption.TITLE_DESC).map { it.title }
        )
        assertEquals(
            listOf("Aurora Skies"),
            MediaLibraryFilterAndSorter.filterAndSortSongs(songs, MediaLibrarySourceFilter.LOCAL, "", MediaSortOption.TITLE_ASC).map { it.title }
        )
        assertEquals(
            listOf("Sunset Drive"),
            MediaLibraryFilterAndSorter.filterAndSortSongs(songs, MediaLibrarySourceFilter.ALL, "midnight", MediaSortOption.TITLE_ASC).map { it.title }
        )
        assertEquals(
            listOf("Aurora Skies", "Sunset Drive"),
            MediaLibraryFilterAndSorter.filterAndSortSongs(songs, MediaLibrarySourceFilter.ALL, "", MediaSortOption.DURATION).map { it.title }
        )
        assertEquals(
            listOf("Aurora Skies", "Sunset Drive"),
            MediaLibraryFilterAndSorter.filterAndSortSongs(songs, MediaLibrarySourceFilter.ALL, "", MediaSortOption.SIZE).map { it.title }
        )

        val folders = MediaLibraryFilterAndSorter.buildUnifiedFolders(songs, listOf(videoA))
        val roadtrip = folders.first { it.displayName == "Roadtrip" }
        assertTrue(roadtrip.isUsb)
        assertEquals(1, roadtrip.audioCount)
        assertEquals(1, roadtrip.videoCount)
    }

    @Test
    fun playlistOps_createRenameAddReorderRemoveAndDelete() {
        var lists = MediaLibraryPlaylistOps.createPlaylist(emptyList(), "Highway Mix", id = "pl_1")
        assertEquals(1, lists.size)
        assertEquals("Highway Mix", lists[0].name)

        lists = MediaLibraryPlaylistOps.addTracksToPlaylist(lists, "pl_1", listOf(trackA.uriString, trackB.uriString, trackA.uriString))
        assertEquals(listOf(trackA.uriString, trackB.uriString), lists[0].trackUris)

        lists = MediaLibraryPlaylistOps.moveTrack(lists, "pl_1", trackB.uriString, -1)
        assertEquals(listOf(trackB.uriString, trackA.uriString), lists[0].trackUris)

        lists = MediaLibraryPlaylistOps.renamePlaylist(lists, "pl_1", "Weekend Drive")
        assertEquals("Weekend Drive", lists[0].name)

        lists = MediaLibraryPlaylistOps.removeTrackFromPlaylist(lists, "pl_1", trackB.uriString)
        assertEquals(listOf(trackA.uriString), lists[0].trackUris)

        lists = MediaLibraryPlaylistOps.deletePlaylist(lists, "pl_1")
        assertTrue(lists.isEmpty())
    }

    @Test
    fun mediaLibraryStore_roundTripsPlaylistsSortAndCachedIndexOffline() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("autodeck_media_library_manager", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        val store = MediaLibraryStore(context)
        assertTrue(store.loadPlaylists().isEmpty())
        assertTrue(store.loadCachedIndex().audioTracks.isEmpty())

        val playlist = MediaPlaylist(
            id = "pl_road",
            name = "Roadtrip",
            trackUris = listOf(trackA.uriString, trackB.uriString),
            createdAtMs = 100L,
            updatedAtMs = 200L
        )
        store.savePlaylists(listOf(playlist))
        store.saveSortOption(MediaSortOption.DURATION)
        store.saveCachedIndex(
            MediaLibraryIndexSnapshot(
                audioTracks = listOf(trackA, trackB),
                videos = listOf(videoA),
                lastScanEpochMs = 1_760_000_000_000L,
                duplicatesRemoved = 3
            )
        )

        val loadedPl = store.loadPlaylists()
        assertEquals(1, loadedPl.size)
        assertEquals("Roadtrip", loadedPl[0].name)
        assertEquals(2, loadedPl[0].trackUris.size)
        assertEquals(MediaSortOption.DURATION, store.loadSortOption())

        val loadedIndex = store.loadCachedIndex()
        assertEquals(2, loadedIndex.audioTracks.size)
        assertEquals(1, loadedIndex.videos.size)
        assertEquals(3, loadedIndex.duplicatesRemoved)
    }

    @Test
    fun mediaLibraryManagerContent_showsEmptyStateAndFolderActionsWithoutFakeData() {
        var addFolderTapped = false
        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                Box(Modifier.size(width = 1280.dp, height = 720.dp)) {
                    MediaLibraryManagerContent(
                        state = MediaLibraryUiState(),
                        onBack = {},
                        onOpenMusicPlayer = {},
                        onOpenVideoPlayer = {},
                        onAddFolder = { addFolderTapped = true },
                        onConnectVolume = {},
                        onRefresh = {},
                        onSelectTab = {},
                        onSetSourceFilter = {},
                        onSetSortOption = {},
                        onSearchQueryChange = {},
                        onSelectArtist = {},
                        onSelectAlbum = {},
                        onSelectFolder = {},
                        onSelectPlaylist = {},
                        onPlayTracks = { _, _ -> },
                        onPlayVideo = {},
                        onToggleFavourite = {},
                        onCreatePlaylist = { _, _ -> },
                        onRenamePlaylist = { _, _ -> },
                        onDeletePlaylist = {},
                        onAddTracksToPlaylist = { _, _ -> },
                        onRemoveTrackFromPlaylist = { _, _ -> },
                        onMoveTrackInPlaylist = { _, _, _ -> },
                        onDismissNotice = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("media_library_manager_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_lib_empty_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_lib_add_folder_button").performClick()
        assertTrue(addFolderTapped)
    }

    @Test
    fun mediaLibraryManagerContent_browsesSongsVideosFoldersPlaylistsAndInvokesPlayers() {
        val playlist = MediaPlaylist(
            id = "pl_1",
            name = "Drive Mix",
            trackUris = listOf(trackA.uriString)
        )
        val stateHolder = mutableStateOf(
            MediaLibraryUiState(
                audioTracks = listOf(trackA, trackB),
                videos = listOf(videoA),
                playlists = listOf(playlist),
                duplicatesRemoved = 2
            )
        )
        var playedTrackTitle: String? = null
        var playedVideoName: String? = null
        var createdPlaylistName: String? = null

        composeTestRule.setContent {
            AutoDeckTheme(themeId = AutoDeckThemeId.ORIGINAL_PURPLE) {
                val state = stateHolder.value
                Box(Modifier.size(width = 1280.dp, height = 720.dp)) {
                    MediaLibraryManagerContent(
                        state = state,
                        onBack = {},
                        onOpenMusicPlayer = {},
                        onOpenVideoPlayer = {},
                        onAddFolder = {},
                        onConnectVolume = {},
                        onRefresh = {},
                        onSelectTab = { stateHolder.value = state.copy(activeTab = it) },
                        onSetSourceFilter = { stateHolder.value = state.copy(sourceFilter = it) },
                        onSetSortOption = { stateHolder.value = state.copy(sortOption = it) },
                        onSearchQueryChange = { stateHolder.value = state.copy(searchQuery = it) },
                        onSelectArtist = { stateHolder.value = state.copy(selectedArtistKey = it) },
                        onSelectAlbum = { stateHolder.value = state.copy(selectedAlbumKey = it) },
                        onSelectFolder = { stateHolder.value = state.copy(selectedFolderKey = it) },
                        onSelectPlaylist = { stateHolder.value = state.copy(selectedPlaylistId = it) },
                        onPlayTracks = { track, _ -> playedTrackTitle = track.title },
                        onPlayVideo = { playedVideoName = it.displayName },
                        onToggleFavourite = {},
                        onCreatePlaylist = { name, _ ->
                            createdPlaylistName = name
                            stateHolder.value = state.copy(
                                playlists = MediaLibraryPlaylistOps.createPlaylist(state.playlists, name, id = "pl_new")
                            )
                        },
                        onRenamePlaylist = { _, _ -> },
                        onDeletePlaylist = {},
                        onAddTracksToPlaylist = { _, _ -> },
                        onRemoveTrackFromPlaylist = { _, _ -> },
                        onMoveTrackInPlaylist = { _, _, _ -> },
                        onDismissNotice = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("media_lib_stat_dupes").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_lib_song_Sunset Drive").assertIsDisplayed().performClick()
        assertEquals("Sunset Drive", playedTrackTitle)

        // Videos tab
        composeTestRule.onNodeWithTag("media_lib_tab_videos").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("media_lib_video_creta_highway.mp4").assertIsDisplayed().performClick()
        assertEquals("creta_highway.mp4", playedVideoName)

        // Playlists tab + create playlist dialog
        composeTestRule.onNodeWithTag("media_lib_tab_playlists").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("media_lib_playlist_card_Drive Mix").assertIsDisplayed()
        composeTestRule.onNodeWithTag("media_lib_create_playlist_button").performClick()
        composeTestRule.onNodeWithTag("media_lib_playlist_name_input").performTextInput("Evening Chill")
        composeTestRule.onNodeWithTag("media_lib_playlist_save_button").performClick()
        assertEquals("Evening Chill", createdPlaylistName)
        composeTestRule.onNodeWithTag("media_lib_playlist_card_Evening Chill").assertIsDisplayed()
    }
}
