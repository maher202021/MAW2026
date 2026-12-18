package com.serviseyem.utils

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * خادم بلاطات محلي سريع على 127.0.0.1 لمحرك MapLibre Native:
 * يخدم البلاطات من حزم MBTiles المحلية + xy_cache + Over-zoom + مصادر CDNs مجانية ومرخصة وغير محجوبة
 * (OpenStreetMap / Esri World Street & Clarity Imagery / OpenTopoMap / NASA GIBS).
 */
object LocalTileServer {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private var executor: ExecutorService? = null
    private var appContext: Context? = null

    @Volatile
    var port: Int = 0
        private set

    fun ensureStarted(context: Context): Int {
        appContext = context.applicationContext
        if (running.get() && port > 0 && serverSocket?.isClosed == false) {
            return port
        }
        synchronized(this) {
            if (running.get() && port > 0 && serverSocket?.isClosed == false) {
                return port
            }
            val ctxForPack = appContext
            if (ctxForPack != null) {
                Thread {
                    runCatching { BundledPacks.installIfNeeded(ctxForPack) }
                }.apply { isDaemon = true; name = "LocalTileServer-PackInit"; start() }
            }
            val socket = ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"))
            serverSocket = socket
            port = socket.localPort
            val pool = Executors.newFixedThreadPool(32)
            executor = pool
            running.set(true)

            val acceptThread = Thread {
                while (running.get() && !socket.isClosed) {
                    try {
                        val client = socket.accept()
                        pool.execute { handleClient(client) }
                    } catch (_: Throwable) {
                        if (!running.get()) break
                    }
                }
            }.apply {
                name = "LocalTileServer-Accept"
                isDaemon = true
                start()
            }
            // keep reference live via daemon thread
            @Suppress("UNUSED_VARIABLE")
            val started = acceptThread.isAlive
            return port
        }
    }

    fun tileUrlTemplate(
        context: Context,
        bucket: String,
        allowNetwork: Boolean = true,
        gibsProduct: String = "viirs_noaa20",
        eumetLayer: String = ""
    ): String {
        val p = ensureStarted(context)
        val params = buildList {
            if (!allowNetwork) add("net=0")
            if (bucket == "gibs") add("gibs=${Uri.encode(gibsProduct)}")
            if (bucket == "eumet" && eumetLayer.isNotBlank()) add("eumet=${Uri.encode(eumetLayer)}")
        }.joinToString("&")
        val suffix = if (params.isNotEmpty()) "?$params" else ""
        return "http://127.0.0.1:$p/tile/$bucket/{z}/{x}/{y}$suffix"
    }

    fun fontsUrlTemplate(context: Context): String {
        val p = ensureStarted(context)
        return "http://127.0.0.1:$p/fonts/{fontstack}/{range}.pbf"
    }

    private fun handleClient(client: Socket) {
        try {
            client.soTimeout = 8_000
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val requestLine = reader.readLine() ?: return
            while (true) {
                val h = reader.readLine() ?: break
                if (h.isEmpty()) break
            }

            val parts = requestLine.split(' ')
            if (parts.size < 2) {
                writeStatus(client, 400, "Bad Request")
                return
            }
            val rawTarget = parts[1]
            val qIdx = rawTarget.indexOf('?')
            val path = if (qIdx >= 0) rawTarget.substring(0, qIdx) else rawTarget
            val query = if (qIdx >= 0) rawTarget.substring(qIdx + 1) else ""

            if (path == "/ping") {
                val body = "OK".toByteArray(Charsets.UTF_8)
                writeBytes(client, "text/plain", body)
                return
            }

            val ctx = appContext
            if (ctx == null) {
                writeStatus(client, 503, "Unavailable")
                return
            }

            if (path.startsWith("/fonts/")) {
                val bytes = serveFontGlyph(ctx, path.removePrefix("/fonts/"))
                if (bytes != null && bytes.isNotEmpty()) {
                    writeBytes(client, "application/x-protobuf", bytes)
                } else {
                    writeStatus(client, 204, "No Content")
                }
                return
            }

            // Expected: /tile/{bucket}/{z}/{x}/{y}
            val segs = path.trim('/').split('/')
            if (segs.size < 5 || segs[0] != "tile") {
                writeStatus(client, 404, "Not Found")
                return
            }

            val bucket = segs[1]
            val z = segs[2].toIntOrNull()
            val x = segs[3].toIntOrNull()
            val yRaw = segs[4].substringBefore('.')
            val y = yRaw.toIntOrNull()
            if (z == null || x == null || y == null) {
                writeStatus(client, 400, "Invalid Tile Coords")
                return
            }

            val queryMap = parseQuery(query)
            val allowNet = queryMap["net"] != "0"
            val gibsProduct = queryMap["gibs"] ?: "viirs_noaa20"
            val eumetLayer = queryMap["eumet"] ?: ""

            val result = OfflineTileInterceptor.serveTileForLocalServerWithMeta(
                context = ctx,
                bucket = bucket,
                z = z,
                x = x,
                y = y,
                gibsProduct = gibsProduct,
                eumetLayer = eumetLayer,
                allowNetwork = allowNet
            )

            if (result == null) {
                if (bucket in setOf("esri_labels", "esri_roads", "gibs", "eumet")) {
                    writeStatus(client, 204, "No Content")
                } else {
                    writeStatus(client, 404, "Not Found")
                }
                return
            }
            writeBytes(client, result.mime, result.bytes, cacheable = !result.isFallback)
        } catch (_: Throwable) {
        } finally {
            runCatching { client.close() }
        }
    }

    private fun serveFontGlyph(context: Context, relPath: String): ByteArray? {
        val safePath = relPath.replace("..", "").trimStart('/')
        if (!safePath.endsWith(".pbf")) return null
        val fontDir = java.io.File(context.cacheDir, "maplibre_fonts")
        val cacheFile = java.io.File(fontDir, safePath)
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            return runCatching { cacheFile.readBytes() }.getOrNull()
        }
        if (!NetworkUtils.hasInternetTransport(context)) return null
        val normalizedStack = safePath.replace("Open Sans", "Noto Sans")
        val remoteUrl = "https://tiles.openfreemap.org/fonts/${normalizedStack.replace(" ", "%20")}"
        var conn: java.net.HttpURLConnection? = null
        return try {
            conn = (java.net.URL(remoteUrl).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 1_500
                readTimeout = 2_000
                instanceFollowRedirects = false
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val maxBytes = 2 * 1024 * 1024
                val baos = java.io.ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                conn.inputStream.use { ins ->
                    while (true) {
                        val n = ins.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > maxBytes) return null
                        baos.write(buf, 0, n)
                    }
                }
                val bytes = baos.toByteArray()
                if (bytes.isNotEmpty()) {
                    runCatching {
                        cacheFile.parentFile?.mkdirs()
                        cacheFile.writeBytes(bytes)
                    }
                    return bytes
                }
            }
            null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    fun shutdown() {
        synchronized(this) {
            running.set(false)
            runCatching { serverSocket?.close() }
            serverSocket = null
            runCatching { executor?.shutdownNow() }
            executor = null
            port = 0
        }
    }

    private fun parseQuery(query: String): Map<String, String> {
        if (query.isBlank()) return emptyMap()
        val out = HashMap<String, String>(4)
        query.split('&').forEach { pair ->
            val idx = pair.indexOf('=')
            if (idx > 0) {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                out[k] = v
            }
        }
        return out
    }

    private fun writeStatus(client: Socket, code: Int, reason: String) {
        val out = client.getOutputStream()
        val header = "HTTP/1.1 $code $reason\r\n" +
            "Content-Length: 0\r\n" +
            "X-Content-Type-Options: nosniff\r\n" +
            "Connection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.flush()
    }

    private fun writeBytes(client: Socket, mime: String, bytes: ByteArray, cacheable: Boolean = true) {
        val out = client.getOutputStream()
        val cacheHeader = if (cacheable) "public, max-age=604800" else "no-store, max-age=0"
        val header = "HTTP/1.1 200 OK\r\n" +
            "Content-Type: $mime\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Cache-Control: $cacheHeader\r\n" +
            "X-Content-Type-Options: nosniff\r\n" +
            "Connection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.US_ASCII))
        out.write(bytes)
        out.flush()
    }
}
