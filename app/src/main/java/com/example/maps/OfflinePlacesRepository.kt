package com.example.maps

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class PlaceCategory(
    val dbValue: String,
    val displayLabel: String
) {
    ALL("all", "All"),
    CITY_TOWN("city", "Cities & Towns"),
    VILLAGE("village", "Villages"),
    STREET_ADDRESS("street", "Streets & Addresses"),
    PETROL_PUMP("petrol_pump", "Petrol Pumps"),
    HOSPITAL("hospital", "Hospitals"),
    RESTAURANT("restaurant", "Restaurants"),
    PARKING("parking", "Parking"),
    OTHER_POI("poi", "More POIs");

    companion object {
        fun fromDb(raw: String?): PlaceCategory {
            val norm = raw?.trim()?.lowercase(Locale.US).orEmpty()
            return when {
                norm in setOf("city", "town", "city_town", "municipality", "district_hq") -> CITY_TOWN
                norm in setOf("village", "hamlet", "suburb") -> VILLAGE
                norm in setOf("street", "address", "road", "highway", "street_address") -> STREET_ADDRESS
                norm in setOf("petrol", "fuel", "petrol_pump", "gas_station", "cng") -> PETROL_PUMP
                norm in setOf("hospital", "clinic", "medical", "pharmacy") -> HOSPITAL
                norm in setOf("restaurant", "cafe", "dhaba", "food") -> RESTAURANT
                norm in setOf("parking") -> PARKING
                else -> OTHER_POI
            }
        }
    }
}

@Immutable
data class OfflinePlaceResult(
    val id: String,
    val name: String,
    val category: PlaceCategory,
    val categoryLabel: String,
    val addressLine: String,
    val cityOrTown: String,
    val district: String,
    val state: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double? = null,
    val isSaved: Boolean = false,
    val savedLabel: String = ""
)

sealed interface PlacesSearchOutcome {
    data object NoPackageInstalled : PlacesSearchOutcome
    data object NoPlacesDatabaseInPackage : PlacesSearchOutcome
    data class Success(val results: List<OfflinePlaceResult>) : PlacesSearchOutcome
    data class Error(val reason: String) : PlacesSearchOutcome
}

/**
 * 100% offline SQLite place & address search engine + persistent saved locations repository.
 *
 * Documented `places.sqlite` table schema:
 * ```sql
 * CREATE TABLE places (
 *   id TEXT PRIMARY KEY,
 *   name TEXT NOT NULL,
 *   category TEXT NOT NULL,      -- city, town, village, street, petrol_pump, hospital, restaurant, parking, poi
 *   address TEXT,
 *   city TEXT,
 *   district TEXT,
 *   state TEXT,
 *   postcode TEXT,
 *   lat REAL NOT NULL,
 *   lon REAL NOT NULL,
 *   importance REAL DEFAULT 0
 * );
 * -- Optional FTS4 index supported automatically if present (compatible with Android API 24+ / Android 10):
 * CREATE VIRTUAL TABLE places_fts USING fts4(name, address, city, district, content='places');
 * ```
 */
class OfflinePlacesRepository(
    private val storageManager: OfflineMapStorageManager
) {

    init {
        ensureSavedPlacesDatabase()
    }

    suspend fun searchPlaces(
        query: String,
        category: PlaceCategory,
        referenceLat: Double?,
        referenceLon: Double?,
        limit: Int = 50
    ): PlacesSearchOutcome = withContext(Dispatchers.IO) {
        val activePkg = storageManager.getActivePackage()
            ?: return@withContext PlacesSearchOutcome.NoPackageInstalled

        val placesFile = MapPackageManifestParser.resolveSafeChild(
            File(activePkg.directoryPath),
            activePkg.manifest.placesFile
        )
        if (!placesFile.isFile || !activePkg.integrity.hasPlacesDatabase) {
            return@withContext PlacesSearchOutcome.NoPlacesDatabaseInPackage
        }

        val savedIds = listSavedPlaces().mapTo(HashSet()) { it.id }

        runCatching {
            SQLiteDatabase.openDatabase(
                placesFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            ).use { db ->
                val hasFts4 = hasFts4Table(db)
                val trimmedQuery = query.trim()

                val results = if (trimmedQuery.isNotEmpty() && hasFts4) {
                    queryViaFts4(db, trimmedQuery, category, limit)
                } else {
                    queryViaParameterizedLike(db, trimmedQuery, category, limit)
                }

                val enriched = results.map { item ->
                    val dist = if (referenceLat != null && referenceLon != null) {
                        haversineMeters(referenceLat, referenceLon, item.latitude, item.longitude)
                    } else null
                    item.copy(
                        distanceMeters = dist,
                        isSaved = item.id in savedIds
                    )
                }.let { list ->
                    if (referenceLat != null && referenceLon != null && trimmedQuery.isBlank()) {
                        list.sortedBy { it.distanceMeters ?: Double.MAX_VALUE }
                    } else {
                        list
                    }
                }
                PlacesSearchOutcome.Success(enriched)
            }
        }.getOrElse { err ->
            PlacesSearchOutcome.Error(err.message ?: "Failed to query offline places database.")
        }
    }

    suspend fun listSavedPlaces(
        referenceLat: Double? = null,
        referenceLon: Double? = null
    ): List<OfflinePlaceResult> = withContext(Dispatchers.IO) {
        ensureSavedPlacesDatabase()
        val file = storageManager.savedPlacesDbFile()
        runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val items = mutableListOf<OfflinePlaceResult>()
                db.rawQuery(
                    """
                    SELECT id, name, category, address, city, district, state, lat, lon, saved_label
                    FROM saved_places
                    ORDER BY created_at_ms DESC
                    """.trimIndent(),
                    null
                ).use { c ->
                    while (c.moveToNext()) {
                        val lat = c.getDouble(7)
                        val lon = c.getDouble(8)
                        val cat = PlaceCategory.fromDb(c.getString(2))
                        items.add(
                            OfflinePlaceResult(
                                id = c.getString(0),
                                name = c.getString(1),
                                category = cat,
                                categoryLabel = cat.displayLabel,
                                addressLine = c.getString(3).orEmpty(),
                                cityOrTown = c.getString(4).orEmpty(),
                                district = c.getString(5).orEmpty(),
                                state = c.getString(6).orEmpty(),
                                latitude = lat,
                                longitude = lon,
                                distanceMeters = if (referenceLat != null && referenceLon != null) {
                                    haversineMeters(referenceLat, referenceLon, lat, lon)
                                } else null,
                                isSaved = true,
                                savedLabel = c.getString(9).orEmpty()
                            )
                        )
                    }
                }
                items
            }
        }.getOrDefault(emptyList())
    }

    suspend fun savePlace(place: OfflinePlaceResult, customLabel: String = "") = withContext(Dispatchers.IO) {
        ensureSavedPlacesDatabase()
        SQLiteDatabase.openDatabase(
            storageManager.savedPlacesDbFile().absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE
        ).use { db ->
            val values = ContentValues().apply {
                put("id", place.id)
                put("name", place.name)
                put("category", place.category.dbValue)
                put("address", place.addressLine)
                put("city", place.cityOrTown)
                put("district", place.district)
                put("state", place.state)
                put("lat", place.latitude)
                put("lon", place.longitude)
                put("saved_label", customLabel)
                put("created_at_ms", System.currentTimeMillis())
            }
            db.insertWithOnConflict("saved_places", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    suspend fun removeSavedPlace(placeId: String) = withContext(Dispatchers.IO) {
        ensureSavedPlacesDatabase()
        SQLiteDatabase.openDatabase(
            storageManager.savedPlacesDbFile().absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE
        ).use { db ->
            db.delete("saved_places", "id = ?", arrayOf(placeId))
        }
    }

    suspend fun recordRecentDestination(place: OfflinePlaceResult) = withContext(Dispatchers.IO) {
        ensureSavedPlacesDatabase()
        SQLiteDatabase.openDatabase(
            storageManager.savedPlacesDbFile().absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE
        ).use { db ->
            val values = ContentValues().apply {
                put("id", place.id)
                put("name", place.name)
                put("category", place.category.dbValue)
                put("address", place.addressLine)
                put("city", place.cityOrTown)
                put("district", place.district)
                put("state", place.state)
                put("lat", place.latitude)
                put("lon", place.longitude)
                put("visited_at_ms", System.currentTimeMillis())
            }
            db.insertWithOnConflict("recent_destinations", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            db.execSQL(
                """
                DELETE FROM recent_destinations WHERE id NOT IN (
                    SELECT id FROM recent_destinations ORDER BY visited_at_ms DESC LIMIT 20
                )
                """.trimIndent()
            )
        }
    }

    suspend fun listRecentDestinations(
        referenceLat: Double? = null,
        referenceLon: Double? = null,
        limit: Int = 12
    ): List<OfflinePlaceResult> = withContext(Dispatchers.IO) {
        ensureSavedPlacesDatabase()
        val savedIds = listSavedPlaces().mapTo(HashSet()) { it.id }
        val file = storageManager.savedPlacesDbFile()
        runCatching {
            SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db ->
                val items = mutableListOf<OfflinePlaceResult>()
                db.rawQuery(
                    """
                    SELECT id, name, category, address, city, district, state, lat, lon
                    FROM recent_destinations
                    ORDER BY visited_at_ms DESC
                    LIMIT ?
                    """.trimIndent(),
                    arrayOf(limit.coerceIn(1, 50).toString())
                ).use { c ->
                    while (c.moveToNext()) {
                        val lat = c.getDouble(7)
                        val lon = c.getDouble(8)
                        val cat = PlaceCategory.fromDb(c.getString(2))
                        val id = c.getString(0)
                        items.add(
                            OfflinePlaceResult(
                                id = id,
                                name = c.getString(1),
                                category = cat,
                                categoryLabel = cat.displayLabel,
                                addressLine = c.getString(3).orEmpty(),
                                cityOrTown = c.getString(4).orEmpty(),
                                district = c.getString(5).orEmpty(),
                                state = c.getString(6).orEmpty(),
                                latitude = lat,
                                longitude = lon,
                                distanceMeters = if (referenceLat != null && referenceLon != null) {
                                    haversineMeters(referenceLat, referenceLon, lat, lon)
                                } else null,
                                isSaved = id in savedIds
                            )
                        )
                    }
                }
                items
            }
        }.getOrDefault(emptyList())
    }

    suspend fun clearRecentDestinations() = withContext(Dispatchers.IO) {
        ensureSavedPlacesDatabase()
        SQLiteDatabase.openDatabase(
            storageManager.savedPlacesDbFile().absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE
        ).use { db ->
            db.delete("recent_destinations", null, null)
        }
    }

    private fun ensureSavedPlacesDatabase() {
        val dbFile = storageManager.savedPlacesDbFile()
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS saved_places (
                    id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    category TEXT NOT NULL,
                    address TEXT,
                    city TEXT,
                    district TEXT,
                    state TEXT,
                    lat REAL NOT NULL,
                    lon REAL NOT NULL,
                    saved_label TEXT,
                    created_at_ms INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS recent_destinations (
                    id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    category TEXT NOT NULL,
                    address TEXT,
                    city TEXT,
                    district TEXT,
                    state TEXT,
                    lat REAL NOT NULL,
                    lon REAL NOT NULL,
                    visited_at_ms INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    private fun hasFts4Table(db: SQLiteDatabase): Boolean {
        return runCatching {
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name='places_fts'",
                null
            ).use { it.moveToFirst() }
        }.getOrDefault(false)
    }

    private fun queryViaFts4(
        db: SQLiteDatabase,
        query: String,
        category: PlaceCategory,
        limit: Int
    ): List<OfflinePlaceResult> {
        val tokens = query
            .replace(Regex("[^a-zA-Z0-9\\s]"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        if (tokens.isEmpty()) return queryViaParameterizedLike(db, "", category, limit)
        val matchExpr = tokens.joinToString(" ") { "$it*" }

        val catAliases = dbValuesForFilter(category)
        val args = ArrayList<String>()
        val sql = buildString {
            append(
                """
                SELECT p.id, p.name, p.category, COALESCE(p.address, ''), COALESCE(p.city, ''),
                       COALESCE(p.district, ''), COALESCE(p.state, ''), p.lat, p.lon
                FROM places p
                JOIN places_fts f ON p.rowid = f.docid
                WHERE places_fts MATCH ?
                """.trimIndent()
            )
            args.add(matchExpr)
            if (catAliases.isNotEmpty()) {
                append(" AND LOWER(p.category) IN (")
                append(catAliases.joinToString(",") { "?" })
                append(")")
                args.addAll(catAliases)
            }
            append(" ORDER BY COALESCE(p.importance, 0) DESC, p.name ASC LIMIT ?")
            args.add(limit.toString())
        }
        return runCatching { readPlaceRows(db, sql, args.toTypedArray()) }
            .getOrElse { queryViaParameterizedLike(db, query, category, limit) }
    }

    private fun queryViaParameterizedLike(
        db: SQLiteDatabase,
        query: String,
        category: PlaceCategory,
        limit: Int
    ): List<OfflinePlaceResult> {
        val args = ArrayList<String>()
        val catAliases = dbValuesForFilter(category)
        val sql = buildString {
            append(
                """
                SELECT id, name, category, COALESCE(address, ''), COALESCE(city, ''),
                       COALESCE(district, ''), COALESCE(state, ''), lat, lon
                FROM places
                WHERE 1=1
                """.trimIndent()
            )
            if (query.isNotBlank()) {
                val pattern = "%$query%"
                append(" AND (name LIKE ? OR address LIKE ? OR city LIKE ? OR district LIKE ?)")
                args.add(pattern)
                args.add(pattern)
                args.add(pattern)
                args.add(pattern)
            }
            if (catAliases.isNotEmpty()) {
                append(" AND LOWER(category) IN (")
                append(catAliases.joinToString(",") { "?" })
                append(")")
                args.addAll(catAliases)
            }
            append(" ORDER BY COALESCE(importance, 0) DESC, name ASC LIMIT ?")
            args.add(limit.toString())
        }
        return readPlaceRows(db, sql, args.toTypedArray())
    }

    private fun readPlaceRows(
        db: SQLiteDatabase,
        sql: String,
        args: Array<String>
    ): List<OfflinePlaceResult> {
        val items = mutableListOf<OfflinePlaceResult>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                val rawCat = c.getString(2)
                val cat = PlaceCategory.fromDb(rawCat)
                items.add(
                    OfflinePlaceResult(
                        id = c.getString(0),
                        name = c.getString(1),
                        category = cat,
                        categoryLabel = cat.displayLabel,
                        addressLine = c.getString(3).orEmpty(),
                        cityOrTown = c.getString(4).orEmpty(),
                        district = c.getString(5).orEmpty(),
                        state = c.getString(6).orEmpty(),
                        latitude = c.getDouble(7),
                        longitude = c.getDouble(8)
                    )
                )
            }
        }
        return items
    }

    private fun dbValuesForFilter(category: PlaceCategory): List<String> = when (category) {
        PlaceCategory.ALL -> emptyList()
        PlaceCategory.CITY_TOWN -> listOf("city", "town", "city_town", "municipality", "district_hq")
        PlaceCategory.VILLAGE -> listOf("village", "hamlet", "suburb")
        PlaceCategory.STREET_ADDRESS -> listOf("street", "address", "road", "highway", "street_address")
        PlaceCategory.PETROL_PUMP -> listOf("petrol", "fuel", "petrol_pump", "gas_station", "cng")
        PlaceCategory.HOSPITAL -> listOf("hospital", "clinic", "medical", "pharmacy")
        PlaceCategory.RESTAURANT -> listOf("restaurant", "cafe", "dhaba", "food")
        PlaceCategory.PARKING -> listOf("parking")
        PlaceCategory.OTHER_POI -> listOf("poi", "other", "bank", "atm", "police", "landmark")
    }

    companion object {
        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
            return 2.0 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
        }
    }
}
