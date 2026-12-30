package com.example.maps

import android.os.StatFs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Strict parser, serializer, path-safety guard, and SHA-256 checksum verifier for AutoDeck
 * offline map package `manifest.json` files.
 */
object MapPackageManifestParser {

    private val SAFE_PACKAGE_ID_REGEX = Regex("^[a-zA-Z0-9._-]{3,64}$")
    private val HEX_SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun parse(jsonText: String): Result<MapPackageManifest> = runCatching {
        val root = JSONObject(jsonText)

        val schemaVersion = root.optInt("schemaVersion", -1)
        require(schemaVersion in 1..MapPackageSpec.CURRENT_SCHEMA_VERSION) {
            "Unsupported map package schemaVersion ($schemaVersion). Update AutoDeck Maps to read this package."
        }

        val minAppSchema = root.optInt("minAppSchemaVersion", 1)
        require(minAppSchema <= MapPackageSpec.CURRENT_SCHEMA_VERSION) {
            "Package requires newer AutoDeck Maps schema v$minAppSchema (app supports v${MapPackageSpec.CURRENT_SCHEMA_VERSION})."
        }

        val packageId = root.optString("packageId").trim()
        require(SAFE_PACKAGE_ID_REGEX.matches(packageId)) {
            "Invalid packageId in manifest.json."
        }

        val regionName = root.optString("regionName").trim()
        require(regionName.isNotBlank()) { "Missing regionName in manifest.json." }

        val version = root.optString("version").trim()
        require(version.isNotBlank()) { "Missing package version in manifest.json." }

        val boundsObj = root.optJSONObject("bounds")
            ?: error("Missing bounds object in manifest.json.")
        val bounds = GeoBounds(
            west = boundsObj.getDouble("west"),
            south = boundsObj.getDouble("south"),
            east = boundsObj.getDouble("east"),
            north = boundsObj.getDouble("north")
        )
        require(bounds.isValid()) { "Invalid geographic bounds in manifest.json." }

        val centerObj = root.optJSONObject("center")
        val centerLat = centerObj?.optDouble("lat", (bounds.south + bounds.north) / 2.0)
            ?: ((bounds.south + bounds.north) / 2.0)
        val centerLon = centerObj?.optDouble("lon", (bounds.west + bounds.east) / 2.0)
            ?: ((bounds.west + bounds.east) / 2.0)
        val defaultZoom = centerObj?.optDouble("zoom", 8.0) ?: 8.0

        val tileFormat = MapTileFormat.fromKey(root.optString("tileFormat"))
            ?: error("Unsupported tileFormat in manifest.json (expected 'mbtiles' or 'pmtiles').")

        val tileFile = sanitizeRelativePath(
            root.optString("tileFile", tileFormat.defaultFileName)
        )
        val routingDir = sanitizeRelativePath(
            root.optString("routingDir", MapPackageSpec.DIR_ROUTING)
        )
        val placesFile = sanitizeRelativePath(
            root.optString("placesFile", MapPackageSpec.FILE_PLACES_SQLITE)
        )
        val stylesDir = sanitizeRelativePath(
            root.optString("stylesDir", MapPackageSpec.DIR_STYLES)
        )
        val attributionFile = sanitizeRelativePath(
            root.optString("attributionFile", MapPackageSpec.FILE_ATTRIBUTION)
        )

        val filesJson = root.optJSONArray("files")
            ?: error("Missing 'files' checksum array in manifest.json.")
        require(filesJson.length() > 0) {
            "Package manifest 'files' array cannot be empty."
        }

        val files = ArrayList<MapPackageFileEntry>(filesJson.length())
        for (i in 0 until filesJson.length()) {
            val item = filesJson.getJSONObject(i)
            val relPath = sanitizeRelativePath(item.getString("path"))
            val sha = item.getString("sha256").trim().lowercase(Locale.US)
            require(HEX_SHA256_REGEX.matches(sha)) {
                "Invalid SHA-256 checksum format for '$relPath' in manifest.json."
            }
            val size = item.optLong("sizeBytes", -1L)
            require(size >= 0L) {
                "Missing or negative sizeBytes for '$relPath' in manifest.json."
            }
            val required = item.optBoolean("required", true)
            files.add(
                MapPackageFileEntry(
                    relativePath = relPath,
                    sha256 = sha,
                    sizeBytes = size,
                    required = required
                )
            )
        }

        val routingObj = root.optJSONObject("routing")
        val profilesArr = routingObj?.optJSONArray("profiles")
        val profiles = buildList {
            if (profilesArr != null) {
                for (i in 0 until profilesArr.length()) {
                    val p = profilesArr.optString(i).trim()
                    if (p.isNotEmpty()) add(p)
                }
            }
            if (isEmpty()) add("car")
        }

        val computedTotalSize = files.sumOf { it.sizeBytes }
        val declaredTotal = root.optLong("totalSizeBytes", computedTotalSize)

        MapPackageManifest(
            schemaVersion = schemaVersion,
            packageId = packageId,
            regionName = regionName,
            regionCode = root.optString("regionCode", "").trim(),
            country = root.optString("country", "").trim(),
            version = version,
            createdAtIso = root.optString("createdAt", "").trim(),
            bounds = bounds,
            centerLat = centerLat.coerceIn(-85.0, 85.0),
            centerLon = centerLon.coerceIn(-180.0, 180.0),
            defaultZoom = defaultZoom.coerceIn(2.0, 20.0),
            tileFormat = tileFormat,
            tileFile = tileFile,
            routingDir = routingDir,
            placesFile = placesFile,
            stylesDir = stylesDir,
            attributionFile = attributionFile,
            attributionText = root.optString("attribution", "").trim(),
            routingEngine = routingObj?.optString("engine", "graphhopper") ?: "graphhopper",
            routingGraphVersion = routingObj?.optString("graphVersion", "8.0") ?: "8.0",
            routingProfiles = profiles,
            placesSchemaVersion = root.optInt(
                "placesSchemaVersion",
                MapPackageSpec.CURRENT_PLACES_SCHEMA_VERSION
            ),
            minAppSchemaVersion = minAppSchema,
            totalSizeBytes = maxOf(declaredTotal, computedTotalSize),
            files = files
        )
    }

    fun serialize(manifest: MapPackageManifest): String {
        val root = JSONObject().apply {
            put("schemaVersion", manifest.schemaVersion)
            put("minAppSchemaVersion", manifest.minAppSchemaVersion)
            put("packageId", manifest.packageId)
            put("regionName", manifest.regionName)
            put("regionCode", manifest.regionCode)
            put("country", manifest.country)
            put("version", manifest.version)
            put("createdAt", manifest.createdAtIso)
            put("tileFormat", manifest.tileFormat.key)
            put("tileFile", manifest.tileFile)
            put("routingDir", manifest.routingDir)
            put("placesFile", manifest.placesFile)
            put("stylesDir", manifest.stylesDir)
            put("attributionFile", manifest.attributionFile)
            put("attribution", manifest.attributionText)
            put("placesSchemaVersion", manifest.placesSchemaVersion)
            put("totalSizeBytes", manifest.totalSizeBytes)
            put("bounds", JSONObject().apply {
                put("west", manifest.bounds.west)
                put("south", manifest.bounds.south)
                put("east", manifest.bounds.east)
                put("north", manifest.bounds.north)
            })
            put("center", JSONObject().apply {
                put("lat", manifest.centerLat)
                put("lon", manifest.centerLon)
                put("zoom", manifest.defaultZoom)
            })
            put("routing", JSONObject().apply {
                put("engine", manifest.routingEngine)
                put("graphVersion", manifest.routingGraphVersion)
                put("profiles", JSONArray(manifest.routingProfiles))
            })
            put("files", JSONArray().apply {
                manifest.files.forEach { entry ->
                    put(JSONObject().apply {
                        put("path", entry.relativePath)
                        put("sha256", entry.sha256)
                        put("sizeBytes", entry.sizeBytes)
                        put("required", entry.required)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun sanitizeRelativePath(raw: String): String {
        val normalized = raw.trim().replace('\\', '/').trimStart('/')
        require(normalized.isNotBlank()) { "Manifest contains an empty file path." }
        val segments = normalized.split('/')
        require(segments.none { it.isEmpty() || it == "." || it == ".." }) {
            "Unsafe relative path '$raw' rejected."
        }
        return segments.joinToString("/")
    }

    fun resolveSafeChild(rootDir: File, relativePath: String): File {
        val clean = sanitizeRelativePath(relativePath)
        val rootCanonical = rootDir.canonicalFile
        val target = File(rootCanonical, clean).canonicalFile
        require(target.path.startsWith(rootCanonical.path + File.separator) || target == rootCanonical) {
            "Path traversal blocked for '$relativePath'."
        }
        return target
    }

    fun computeSha256(file: File, onBytesRead: ((Long) -> Unit)? = null): String {
        return file.inputStream().buffered(64 * 1024).use { input ->
            computeSha256(input, onBytesRead)
        }
    }

    fun computeSha256(input: InputStream, onBytesRead: ((Long) -> Unit)? = null): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var read: Int
        while (input.read(buffer).also { read = it } != -1) {
            digest.update(buffer, 0, read)
            onBytesRead?.invoke(read.toLong())
        }
        return digest.digest().joinToString("") { byte ->
            "%02x".format(Locale.US, byte.toInt() and 0xFF)
        }
    }

    fun availableStorageBytes(directory: File): Long {
        if (!directory.exists()) {
            directory.mkdirs()
        }
        return runCatching {
            StatFs(directory.absolutePath).availableBytes
        }.getOrDefault(0L)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }
}
