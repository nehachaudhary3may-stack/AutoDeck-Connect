package com.example.maps

import android.database.sqlite.SQLiteDatabase
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class MbtilesMetadata(
    val name: String,
    val format: String,
    val minZoom: Int,
    val maxZoom: Int,
    val bounds: String?,
    val vectorLayersJson: String?
)

/**
 * Local-only (`127.0.0.1`) loopback HTTP tile server backed directly by SQLite `.mbtiles`
 * files stored in AutoDeck's private storage.
 *
 * - Never binds external interfaces or sends network requests.
 * - Reads MBTiles `metadata` and `tiles` tables, converting standard XYZ `y` coordinates to
 *   MBTiles TMS `tile_row = (1 shl z) - 1 - y`.
 * - Automatically sets `Content-Type` and `Content-Encoding: gzip` when `.pbf` vector tiles
 *   begin with gzip magic bytes (`0x1F 0x8B`).
 */
class MbtilesLocalTileServer {

    private var db: SQLiteDatabase? = null
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private var acceptThread: Thread? = null
    private val running = AtomicBoolean(false)

    @Volatile
    var metadata: MbtilesMetadata? = null
        private set

    @Volatile
    var baseTileUrlTemplate: String? = null
        private set

    @Synchronized
    fun start(mbtilesFile: File): Result<MbtilesMetadata> = runCatching {
        stop()
        require(mbtilesFile.isFile) { "MBTiles file does not exist: ${mbtilesFile.absolutePath}" }

        val openedDb = SQLiteDatabase.openDatabase(
            mbtilesFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY
        )
        val meta = readMetadata(openedDb)
        val socket = ServerSocket(0, 24, InetAddress.getByName("127.0.0.1"))
        val pool = Executors.newFixedThreadPool(4)

        db = openedDb
        metadata = meta
        serverSocket = socket
        executor = pool
        running.set(true)

        val ext = meta.format.lowercase().ifBlank { "pbf" }
        baseTileUrlTemplate = "http://127.0.0.1:${socket.localPort}/tiles/{z}/{x}/{y}.$ext"

        acceptThread = Thread({
            while (running.get() && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                pool.execute { handleClient(client) }
            }
        }, "AutoDeckMbtilesServer").apply {
            isDaemon = true
            start()
        }

        meta
    }

    @Synchronized
    fun stop() {
        running.set(false)
        baseTileUrlTemplate = null
        metadata = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { acceptThread?.interrupt() }
        acceptThread = null
        runCatching { executor?.shutdownNow() }
        executor = null
        runCatching { db?.close() }
        db = null
    }

    fun readTile(z: Int, x: Int, xyzY: Int): ByteArray? {
        val activeDb = db ?: return null
        if (z < 0 || z > 22) return null
        val tmsY = (1 shl z) - 1 - xyzY
        if (x < 0 || tmsY < 0) return null
        return runCatching {
            activeDb.rawQuery(
                "SELECT tile_data FROM tiles WHERE zoom_level = ? AND tile_column = ? AND tile_row = ? LIMIT 1",
                arrayOf(z.toString(), x.toString(), tmsY.toString())
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getBlob(0) else null
            }
        }.getOrNull()
    }

    private fun readMetadata(database: SQLiteDatabase): MbtilesMetadata {
        val map = HashMap<String, String>()
        database.rawQuery("SELECT name, value FROM metadata", null).use { c ->
            while (c.moveToNext()) {
                val k = c.getString(0)?.trim().orEmpty()
                val v = c.getString(1)?.trim().orEmpty()
                if (k.isNotEmpty()) map[k] = v
            }
        }
        return MbtilesMetadata(
            name = map["name"] ?: "AutoDeck Offline Map",
            format = (map["format"] ?: "pbf").lowercase(),
            minZoom = map["minzoom"]?.toIntOrNull() ?: 0,
            maxZoom = map["maxzoom"]?.toIntOrNull() ?: 14,
            bounds = map["bounds"],
            vectorLayersJson = map["json"]
        )
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            runCatching {
                sock.soTimeout = 4_000
                val input = BufferedInputStream(sock.getInputStream())
                val requestLine = readLine(input) ?: return
                // Drain remaining request headers cleanly
                var line = readLine(input)
                while (!line.isNullOrEmpty()) {
                    line = readLine(input)
                }

                val parts = requestLine.split(' ')
                if (parts.size < 2 || !parts[0].equals("GET", ignoreCase = true)) {
                    writeSimpleResponse(sock.getOutputStream(), 405, "Method Not Allowed")
                    return
                }

                val path = parts[1].substringBefore('?')
                val match = TILE_PATH_REGEX.matchEntire(path)
                if (match == null) {
                    writeSimpleResponse(sock.getOutputStream(), 404, "Not Found")
                    return
                }

                val z = match.groupValues[1].toIntOrNull()
                val x = match.groupValues[2].toIntOrNull()
                val y = match.groupValues[3].toIntOrNull()
                val ext = match.groupValues[4].lowercase()
                if (z == null || x == null || y == null) {
                    writeSimpleResponse(sock.getOutputStream(), 400, "Bad Tile Coordinates")
                    return
                }

                val tileBytes = readTile(z, x, y)
                if (tileBytes == null || tileBytes.isEmpty()) {
                    writeSimpleResponse(sock.getOutputStream(), 204, "No Content")
                    return
                }

                val contentType = when (ext) {
                    "pbf", "mvt" -> "application/x-protobuf"
                    "png" -> "image/png"
                    "jpg", "jpeg" -> "image/jpeg"
                    "webp" -> "image/webp"
                    else -> "application/octet-stream"
                }
                val isGzip = tileBytes.size >= 2 &&
                    tileBytes[0] == 0x1F.toByte() &&
                    tileBytes[1] == 0x8B.toByte()

                val headers = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: $contentType\r\n")
                    append("Content-Length: ${tileBytes.size}\r\n")
                    if (isGzip && (ext == "pbf" || ext == "mvt")) {
                        append("Content-Encoding: gzip\r\n")
                    }
                    append("Cache-Control: max-age=86400\r\n")
                    append("Connection: close\r\n\r\n")
                }
                val out = sock.getOutputStream()
                out.write(headers.toByteArray(Charsets.US_ASCII))
                out.write(tileBytes)
                out.flush()
            }
        }
    }

    private fun writeSimpleResponse(out: OutputStream, code: Int, message: String) {
        val resp = "HTTP/1.1 $code $message\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
        out.write(resp.toByteArray(Charsets.US_ASCII))
        out.flush()
    }

    private fun readLine(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream(128)
        var b = input.read()
        if (b == -1) return null
        while (b != -1 && b != '\n'.code) {
            if (b != '\r'.code) baos.write(b)
            if (baos.size() > 4096) break
            b = input.read()
        }
        return baos.toString("US-ASCII")
    }

    companion object {
        private val TILE_PATH_REGEX = Regex("^/tiles/(\\d+)/(\\d+)/(\\d+)\\.([a-zA-Z0-9]+)$")
    }
}
