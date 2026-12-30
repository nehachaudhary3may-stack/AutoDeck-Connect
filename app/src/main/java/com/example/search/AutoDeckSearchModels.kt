package com.example.search

import androidx.compose.runtime.Immutable
import com.example.data.FuelMileageRecord
import com.example.data.VehicleExpenseRecord
import com.example.data.VehicleProfile
import com.example.launcher.AutoDeckShortcutScreen
import com.example.launcher.InstalledApp
import com.example.medialibrary.MediaPlaylist
import com.example.music.UsbAudioTrack
import com.example.reminders.DrivingReminderItem
import com.example.video.VideoLibraryItem
import java.util.Locale

enum class SearchResultCategory(
    val key: String,
    val label: String
) {
    ALL("all", "All"),
    APPS("apps", "Apps"),
    SCREENS("screens", "Screens & Settings"),
    MEDIA("media", "Media"),
    DOCUMENTS("documents", "Documents"),
    RECORDS("records", "Vehicle Records")
}

sealed interface SearchActionTarget {
    data class LaunchApp(val app: InstalledApp) : SearchActionTarget
    data class OpenScreen(val screen: AutoDeckShortcutScreen) : SearchActionTarget
    data class OpenRoute(val routeKey: String) : SearchActionTarget
    data class PlayAudioTrack(val track: UsbAudioTrack) : SearchActionTarget
    data class OpenVideo(val video: VideoLibraryItem) : SearchActionTarget
    data class OpenPlaylist(val playlist: MediaPlaylist) : SearchActionTarget
}

@Immutable
data class AutoDeckSearchItem(
    val id: String,
    val category: SearchResultCategory,
    val title: String,
    val subtitle: String,
    val badge: String,
    val searchableText: String,
    val target: SearchActionTarget
)

@Immutable
data class SearchIndexCounts(
    val appCount: Int = 0,
    val screenCount: Int = 0,
    val mediaCount: Int = 0,
    val documentCount: Int = 0,
    val recordCount: Int = 0
)

/**
 * Pure offline search index builder and ranker for AutoDeck Search.
 * Strictly indexes ONLY real items present on the device — never fabricates results.
 */
object AutoDeckSearchEngine {

    private data class SettingsSectionAlias(
        val key: String,
        val title: String,
        val subtitle: String,
        val keywords: String,
        val screen: AutoDeckShortcutScreen
    )

    private val SETTINGS_ALIASES = listOf(
        SettingsSectionAlias(
            key = "settings_theme_day_night",
            title = "Theme & Day/Night Appearance",
            subtitle = "AutoDeck Settings • Obsidian Cobalt, Light, Dark & seasonal themes",
            keywords = "theme colour color dark light obsidian cobalt wallpaper icons",
            screen = AutoDeckShortcutScreen.THEME_GALLERY
        ),
        SettingsSectionAlias(
            key = "settings_sound_eq",
            title = "Sound Studio & Equalizer",
            subtitle = "AutoDeck Settings • 10-band EQ, bass & cabin acoustics",
            keywords = "sound audio equalizer eq bass treble volume speaker balance fader",
            screen = AutoDeckShortcutScreen.EQUALIZER
        ),
        SettingsSectionAlias(
            key = "settings_voice_wake",
            title = "Voice & Wake Word Settings",
            subtitle = "AutoDeck Settings • Creta wake word & custom voice phrases",
            keywords = "voice creta vosk microphone wake word commands speech offline",
            screen = AutoDeckShortcutScreen.VOICE_CUSTOMIZER
        ),
        SettingsSectionAlias(
            key = "settings_expiry_reminders",
            title = "Document Expiry & Driving Reminders",
            subtitle = "AutoDeck Settings • Break timer, servicing & document alerts",
            keywords = "reminder expiry alert notification break puc insurance service",
            screen = AutoDeckShortcutScreen.DRIVING_REMINDERS
        ),
        SettingsSectionAlias(
            key = "settings_startup_welcome",
            title = "Startup Welcome & Driver Name",
            subtitle = "AutoDeck Settings • Welcome screen, animation & safety reminder",
            keywords = "startup boot welcome animation driver name greeting safety",
            screen = AutoDeckShortcutScreen.STARTUP_STUDIO
        ),
        SettingsSectionAlias(
            key = "settings_valet_quiet",
            title = "Valet, Quiet & Passenger Modes",
            subtitle = "AutoDeck Settings • Cabin privacy & passenger entertainment",
            keywords = "valet quiet pin privacy lock passenger mode co-driver",
            screen = AutoDeckShortcutScreen.PASSENGER_MODE
        )
    )

    fun buildIndex(
        installedApps: List<InstalledApp>,
        audioTracks: List<UsbAudioTrack>,
        videos: List<VideoLibraryItem>,
        playlists: List<MediaPlaylist>,
        vehicleProfile: VehicleProfile,
        drivingReminders: List<DrivingReminderItem>,
        mileageRecords: List<FuelMileageRecord>,
        budgetExpenses: List<VehicleExpenseRecord>
    ): List<AutoDeckSearchItem> {
        val items = mutableListOf<AutoDeckSearchItem>()

        // 1. Installed Apps (real device packages only)
        installedApps
            .distinctBy { it.packageName }
            .forEach { app ->
                items.add(
                    AutoDeckSearchItem(
                        id = "app_${app.packageName}",
                        category = SearchResultCategory.APPS,
                        title = app.label,
                        subtitle = app.packageName,
                        badge = if (app.isDetectedBridgeApp) "Bridge App" else "App",
                        searchableText = "${app.label} ${app.packageName}".lowercase(Locale.ROOT),
                        target = SearchActionTarget.LaunchApp(app)
                    )
                )
            }

        // 2. AutoDeck Screens & Settings
        AutoDeckShortcutScreen.entries.forEach { screen ->
            items.add(
                AutoDeckSearchItem(
                    id = "screen_${screen.key}",
                    category = SearchResultCategory.SCREENS,
                    title = screen.title,
                    subtitle = screen.subtitle,
                    badge = "Screen",
                    searchableText = "${screen.title} ${screen.subtitle} ${screen.key.replace('_', ' ')}".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenScreen(screen)
                )
            )
        }
        SETTINGS_ALIASES.forEach { alias ->
            items.add(
                AutoDeckSearchItem(
                    id = alias.key,
                    category = SearchResultCategory.SCREENS,
                    title = alias.title,
                    subtitle = alias.subtitle,
                    badge = "Setting",
                    searchableText = "${alias.title} ${alias.subtitle} ${alias.keywords}".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenScreen(alias.screen)
                )
            )
        }

        // 3. Local Music & Video Library (deduplicated by URI; never demo/fake entries)
        audioTracks
            .filterNot { it.isDemoTrack }
            .distinctBy { it.uriString }
            .forEach { track ->
                val title = track.title.ifBlank { track.displayName }
                val metaParts = listOf(track.artist, track.album, track.folderName)
                    .filter { it.isNotBlank() && !it.equals("unknown", ignoreCase = true) }
                val subtitle = if (metaParts.isNotEmpty()) metaParts.joinToString(" • ") else "Local audio track"
                items.add(
                    AutoDeckSearchItem(
                        id = "audio_${track.uriString}",
                        category = SearchResultCategory.MEDIA,
                        title = title,
                        subtitle = subtitle,
                        badge = "Song",
                        searchableText = "$title ${track.displayName} ${track.artist} ${track.album} ${track.folderName} music song audio"
                            .lowercase(Locale.ROOT),
                        target = SearchActionTarget.PlayAudioTrack(track)
                    )
                )
            }

        videos
            .distinctBy { it.uriString }
            .forEach { video ->
                val subtitle = listOfNotNull(
                    video.folderName.takeIf { it.isNotBlank() },
                    "Parked video"
                ).joinToString(" • ")
                items.add(
                    AutoDeckSearchItem(
                        id = "video_${video.uriString}",
                        category = SearchResultCategory.MEDIA,
                        title = video.displayName,
                        subtitle = subtitle,
                        badge = "Video",
                        searchableText = "${video.displayName} ${video.folderName} video movie".lowercase(Locale.ROOT),
                        target = SearchActionTarget.OpenVideo(video)
                    )
                )
            }

        playlists
            .distinctBy { it.id }
            .forEach { playlist ->
                val countLabel = if (playlist.trackUris.size == 1) "1 track" else "${playlist.trackUris.size} tracks"
                items.add(
                    AutoDeckSearchItem(
                        id = "playlist_${playlist.id}",
                        category = SearchResultCategory.MEDIA,
                        title = playlist.name,
                        subtitle = "Playlist • $countLabel",
                        badge = "Playlist",
                        searchableText = "${playlist.name} playlist music".lowercase(Locale.ROOT),
                        target = SearchActionTarget.OpenPlaylist(playlist)
                    )
                )
            }

        // 4. Supported Vehicle Documents (only entries that actually contain saved data)
        if (vehicleProfile.pucExpiryDate.isNotBlank() ||
            vehicleProfile.pucRecord.documentNumber.isNotBlank() ||
            vehicleProfile.pucRecord.attachmentLocalPath.isNotBlank()
        ) {
            val sub = listOfNotNull(
                vehicleProfile.pucExpiryDate.takeIf { it.isNotBlank() }?.let { "Expires $it" },
                vehicleProfile.pucRecord.documentNumber.takeIf { it.isNotBlank() }?.let { "No. $it" }
            ).joinToString(" • ").ifBlank { "Saved PUC record" }
            items.add(
                AutoDeckSearchItem(
                    id = "doc_puc",
                    category = SearchResultCategory.DOCUMENTS,
                    title = "PUC Certificate",
                    subtitle = sub,
                    badge = "Document",
                    searchableText = "puc pollution emission certificate ${vehicleProfile.pucExpiryDate} ${vehicleProfile.pucRecord.documentNumber} ${vehicleProfile.pucRecord.notes}".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("document_centre")
                )
            )
        }

        if (vehicleProfile.insuranceExpiryDate.isNotBlank() ||
            vehicleProfile.insuranceRecord.documentNumber.isNotBlank() ||
            vehicleProfile.insuranceRecord.attachmentLocalPath.isNotBlank()
        ) {
            val sub = listOfNotNull(
                vehicleProfile.insuranceExpiryDate.takeIf { it.isNotBlank() }?.let { "Expires $it" },
                vehicleProfile.insuranceRecord.documentNumber.takeIf { it.isNotBlank() }?.let { "Policy $it" }
            ).joinToString(" • ").ifBlank { "Saved insurance policy" }
            items.add(
                AutoDeckSearchItem(
                    id = "doc_insurance",
                    category = SearchResultCategory.DOCUMENTS,
                    title = "Vehicle Insurance",
                    subtitle = sub,
                    badge = "Document",
                    searchableText = "insurance policy renewal ${vehicleProfile.insuranceExpiryDate} ${vehicleProfile.insuranceRecord.documentNumber} ${vehicleProfile.insuranceRecord.notes}".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("document_centre")
                )
            )
        }

        if (vehicleProfile.rcRegistrationExpiryDate.isNotBlank() ||
            vehicleProfile.rcInformation.isNotBlank() ||
            vehicleProfile.registrationNumber.isNotBlank() ||
            vehicleProfile.rcRegistrationRecord.attachmentLocalPath.isNotBlank()
        ) {
            val sub = listOfNotNull(
                vehicleProfile.registrationNumber.takeIf { it.isNotBlank() },
                vehicleProfile.rcRegistrationExpiryDate.takeIf { it.isNotBlank() }?.let { "Expires $it" }
            ).joinToString(" • ").ifBlank { "Saved RC information" }
            items.add(
                AutoDeckSearchItem(
                    id = "doc_rc_registration",
                    category = SearchResultCategory.DOCUMENTS,
                    title = "RC Registration",
                    subtitle = sub,
                    badge = "Document",
                    searchableText = "rc registration certificate ${vehicleProfile.registrationNumber} ${vehicleProfile.rcInformation} ${vehicleProfile.rcRegistrationExpiryDate}".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("document_centre")
                )
            )
        }

        if (vehicleProfile.rcFitnessExpiryDate.isNotBlank() ||
            vehicleProfile.rcFitnessRecord.documentNumber.isNotBlank() ||
            vehicleProfile.rcFitnessRecord.attachmentLocalPath.isNotBlank()
        ) {
            val sub = listOfNotNull(
                vehicleProfile.rcFitnessExpiryDate.takeIf { it.isNotBlank() }?.let { "Expires $it" },
                vehicleProfile.rcFitnessRecord.documentNumber.takeIf { it.isNotBlank() }
            ).joinToString(" • ").ifBlank { "Saved fitness certificate" }
            items.add(
                AutoDeckSearchItem(
                    id = "doc_rc_fitness",
                    category = SearchResultCategory.DOCUMENTS,
                    title = "Fitness Certificate",
                    subtitle = sub,
                    badge = "Document",
                    searchableText = "fitness certificate rc ${vehicleProfile.rcFitnessExpiryDate} ${vehicleProfile.rcFitnessRecord.documentNumber}".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("document_centre")
                )
            )
        }

        vehicleProfile.sanitizedCustomDocuments.forEach { doc ->
            val title = doc.documentName.ifBlank { "Vehicle Document" }
            val sub = listOfNotNull(
                doc.expiryDate.takeIf { it.isNotBlank() }?.let { "Expires $it" },
                doc.documentNumber.takeIf { it.isNotBlank() }?.let { "No. $it" }
            ).joinToString(" • ").ifBlank { "Digital Glovebox document" }
            items.add(
                AutoDeckSearchItem(
                    id = "doc_custom_${doc.id}",
                    category = SearchResultCategory.DOCUMENTS,
                    title = title,
                    subtitle = sub,
                    badge = "Document",
                    searchableText = "$title ${doc.expiryDate} ${doc.documentNumber} ${doc.notes} ${doc.categoryKey} document".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("document_centre")
                )
            )
        }

        // 5. Vehicle Records (maintenance, reminders, fuel log, budget expenses)
        vehicleProfile.maintenanceRecords.forEach { rec ->
            val title = rec.title.ifBlank { rec.entryType.label }
            val sub = listOfNotNull(
                rec.serviceDate.takeIf { it.isNotBlank() },
                rec.serviceCenter.takeIf { it.isNotBlank() },
                rec.odometerKm.takeIf { it > 0 }?.let { "$it km" }
            ).joinToString(" • ").ifBlank { "Maintenance record" }
            items.add(
                AutoDeckSearchItem(
                    id = "rec_maint_${rec.id}",
                    category = SearchResultCategory.RECORDS,
                    title = title,
                    subtitle = sub,
                    badge = rec.entryType.label,
                    searchableText = "$title ${rec.serviceDate} ${rec.serviceCenter} ${rec.workPerformed} ${rec.partsSummary} ${rec.notes} service maintenance".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("vehicle_info_maintenance")
                )
            )
        }

        vehicleProfile.reminders.forEach { rem ->
            val title = rem.title.ifBlank { "Vehicle Care Reminder" }
            val sub = listOfNotNull(
                rem.category.takeIf { it.isNotBlank() },
                rem.dueDate.takeIf { it.isNotBlank() }?.let { "Due $it" },
                if (rem.isCompleted) "Completed" else null
            ).joinToString(" • ")
            items.add(
                AutoDeckSearchItem(
                    id = "rec_vrem_${rem.id}",
                    category = SearchResultCategory.RECORDS,
                    title = title,
                    subtitle = sub,
                    badge = "Reminder",
                    searchableText = "$title ${rem.category} ${rem.dueDate} vehicle care reminder".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("driving_reminders")
                )
            )
        }

        drivingReminders.forEach { rem ->
            val sub = "${rem.category.label} • ${if (rem.enabled) "Enabled" else "Paused"}"
            items.add(
                AutoDeckSearchItem(
                    id = "rec_drem_${rem.id}",
                    category = SearchResultCategory.RECORDS,
                    title = rem.title,
                    subtitle = sub,
                    badge = "Check",
                    searchableText = "${rem.title} ${rem.notes} ${rem.category.label} driving reminder".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("driving_reminders")
                )
            )
        }

        mileageRecords.forEach { entry ->
            val station = entry.stationName.ifBlank { "Fuel Refill" }
            val sub = "${entry.dateText} • ${entry.odometerKm} km • ${entry.fuelLitres} L"
            items.add(
                AutoDeckSearchItem(
                    id = "rec_fuel_${entry.id}",
                    category = SearchResultCategory.RECORDS,
                    title = station,
                    subtitle = sub,
                    badge = "Fuel Log",
                    searchableText = "$station ${entry.dateText} ${entry.odometerKm} ${entry.notes} fuel mileage petrol diesel".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("mileage_studio")
                )
            )
        }

        budgetExpenses.forEach { exp ->
            val sub = "${exp.category.label} • ${exp.dateText} • ₹${exp.amountInr.toInt()}"
            items.add(
                AutoDeckSearchItem(
                    id = "rec_exp_${exp.id}",
                    category = SearchResultCategory.RECORDS,
                    title = exp.title,
                    subtitle = sub,
                    badge = "Expense",
                    searchableText = "${exp.title} ${exp.category.label} ${exp.dateText} ${exp.notes} expense budget cost".lowercase(Locale.ROOT),
                    target = SearchActionTarget.OpenRoute("budget_dashboard")
                )
            )
        }

        return items
    }

    fun computeCounts(index: List<AutoDeckSearchItem>): SearchIndexCounts = SearchIndexCounts(
        appCount = index.count { it.category == SearchResultCategory.APPS },
        screenCount = index.count { it.category == SearchResultCategory.SCREENS },
        mediaCount = index.count { it.category == SearchResultCategory.MEDIA },
        documentCount = index.count { it.category == SearchResultCategory.DOCUMENTS },
        recordCount = index.count { it.category == SearchResultCategory.RECORDS }
    )

    fun search(
        index: List<AutoDeckSearchItem>,
        rawQuery: String,
        filter: SearchResultCategory = SearchResultCategory.ALL
    ): List<AutoDeckSearchItem> {
        val trimmed = rawQuery.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return emptyList()
        val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }

        return index
            .asSequence()
            .filter { filter == SearchResultCategory.ALL || it.category == filter }
            .mapNotNull { item ->
                val matchesAll = tokens.all { token -> item.searchableText.contains(token) }
                if (!matchesAll) return@mapNotNull null
                val titleLower = item.title.lowercase(Locale.ROOT)
                val rank = when {
                    titleLower == trimmed -> 0
                    titleLower.startsWith(trimmed) -> 1
                    titleLower.contains(trimmed) -> 2
                    tokens.all { titleLower.contains(it) } -> 3
                    else -> 4
                }
                rank to item
            }
            .sortedWith(
                compareBy<Pair<Int, AutoDeckSearchItem>> { it.first }
                    .thenBy { it.second.category.ordinal }
                    .thenBy { it.second.title.lowercase(Locale.ROOT) }
            )
            .map { it.second }
            .take(80)
            .toList()
    }
}
