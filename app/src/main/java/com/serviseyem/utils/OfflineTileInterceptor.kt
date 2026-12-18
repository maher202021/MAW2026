package com.serviseyem.utils

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

data class RegionInfo(
    val id: String,
    val name: String,
    val minZ: Int,
    val maxZ: Int,
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val filePath: String,
    val format: String = "png"
)

// [نظام خرائط وملاحة عالمي - ملكنا]
object BundledPacks {
    private const val BUNDLED_ID = "yemen_low"
    private const val ASSET_NAME = "base_lowzoom.mbtiles"
    private const val BUNDLED_VERSION = 1

    fun installIfNeeded(context: Context) {
        try {
            val appCtx = context.applicationContext
            val targetDb = RegionPackManager.mbtilesFile(appCtx, BUNDLED_ID)
            val marker = RegionPackManager.markerFile(appCtx, BUNDLED_ID)
            if (targetDb.exists() && targetDb.length() > 10_000L && marker.exists()) {
                val obj = runCatching { JSONObject(marker.readText()) }.getOrNull()
                if (obj != null && obj.optInt("version", 0) >= BUNDLED_VERSION) {
                    return
                }
            }

            val assetList = appCtx.assets.list("") ?: return
            if (ASSET_NAME !in assetList) return

            val tmpFile = File(RegionPackManager.dir(appCtx), "$BUNDLED_ID.tmp")
            appCtx.assets.open(ASSET_NAME).use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                    }
                    output.fd.sync()
                }
            }

            if (RegionPackManager.looksLikeMbtiles(tmpFile)) {
                if (targetDb.exists()) targetDb.delete()
                if (!tmpFile.renameTo(targetDb)) {
                    tmpFile.copyTo(targetDb, overwrite = true)
                    tmpFile.delete()
                }
                val sizeMb = (targetDb.length() / (1024L * 1024L)).coerceAtLeast(1L)
                RegionPackManager.writeMarker(
                    context = appCtx,
                    id = BUNDLED_ID,
                    name = "اليمن الأساسية (مدمجة)",
                    minZ = 0,
                    maxZ = 9,
                    minLat = 11.5,
                    maxLat = 19.2,
                    minLon = 41.0,
                    maxLon = 54.7,
                    format = "png",
                    version = BUNDLED_VERSION,
                    sizeMb = sizeMb
                )
                OfflineTileInterceptor.invalidateRegions()
            } else {
                tmpFile.delete()
            }
        } catch (_: Exception) {
        }
    }
}

// [نظام خرائط وملاحة عالمي - ملكنا]
object OfflineTileInterceptor {
    private val OSM_TILE_REGEX = Regex("^/(?:[^/]+/)*(\\d{1,2})/(\\d+)/(\\d+)(?:@\\dx)?\\.(png|jpg|jpeg|webp)$", RegexOption.IGNORE_CASE)
    private val ESRI_ZYX_REGEX = Regex("^/.*/tile/(\\d{1,2})/(\\d+)/(\\d+)$", RegexOption.IGNORE_CASE)

    const val CACHE_VERSION = 4
    private const val PREFS_NAME = "tile_cache_prefs"
    private const val KEY_CACHE_VERSION = "cache_version"
    private const val TILE_TTL_MS = 14L * 24L * 60L * 60L * 1000L

    private val CACHEABLE_HOSTS = setOf(
        "clarity.maptiles.arcgis.com",
        "tile.openstreetmap.org",
        "a.tile.openstreetmap.org",
        "b.tile.openstreetmap.org",
        "c.tile.openstreetmap.org",
        "server.arcgisonline.com",
        "services.arcgisonline.com",
        "wayback.maptiles.arcgis.com",
        "tiles.maps.eox.at",
        "tile.openstreetmap.be",
        "tile.openstreetmap.fr",
        "a.tile.openstreetmap.fr",
        "b.tile.openstreetmap.fr",
        "c.tile.openstreetmap.fr",
        "tile.opentopomap.org",
        "a.tile.opentopomap.org",
        "b.tile.opentopomap.org",
        "c.tile.opentopomap.org",
        "gibs.earthdata.nasa.gov"
    )

    private const val HOST_COOLDOWN_MS = 45_000L
    private val hostCooldownUntilMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

    @Volatile
    private var cacheMigrated = false

    @Volatile
    private var regionIndex: List<RegionInfo>? = null
    private val indexLock = Any()
    private val dbLock = Any()

    private val ramTileCache = object : android.util.LruCache<String, Pair<String, ByteArray>>(36 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Pair<String, ByteArray>): Int = value.second.size.coerceAtLeast(1)
    }

    private val overzoomMissCache = android.util.LruCache<String, Long>(2048)
    private const val OVERZOOM_MISS_TTL_MS = 10_000L

    @Volatile
    private var worldPrewarmStarted = false

    private val regionDbs = object : LinkedHashMap<String, SQLiteDatabase>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SQLiteDatabase>?): Boolean {
            if (size > 3 && eldest != null) {
                try {
                    eldest.value.close()
                } catch (_: Exception) {
                }
                return true
            }
            return false
        }
    }

    fun migrateCacheIfNeeded(context: Context): Boolean {
        if (cacheMigrated) return false
        synchronized(this) {
            if (cacheMigrated) return false
            val appCtx = context.applicationContext
            val sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedVer = sp.getInt(KEY_CACHE_VERSION, 0)
            var didMigrate = false
            if (savedVer < CACHE_VERSION) {
                try {
                    tileCacheDir(appCtx).deleteRecursively()
                    File(appCtx.cacheDir, "WebView").deleteRecursively()
                    File(appCtx.cacheDir, "tiles").deleteRecursively()
                } catch (_: Exception) {
                }
                sp.edit().putInt(KEY_CACHE_VERSION, CACHE_VERSION).apply()
                didMigrate = true
            }
            cacheMigrated = true
            return didMigrate
        }
    }

    @Volatile
    private var cachedTileCacheRoot: File? = null

    private fun tileCacheDir(context: Context): File {
        cachedTileCacheRoot?.let { if (it.exists()) return it }
        return File(context.applicationContext.cacheDir, "tile_cache_v$CACHE_VERSION").apply {
            mkdirs()
            cachedTileCacheRoot = this
        }
    }

    private fun xyCacheFile(context: Context, bucket: String, z: Int, x: Int, y: Int): File {
        return File(tileCacheDir(context), "xy_cache/$bucket/$z/$x/$y.tile")
    }

    internal fun layerBucket(host: String, path: String): String {
        val h = host.lowercase()
        val p = path.lowercase()
        return when {
            p.contains("world_transportation") -> "esri_roads"
            p.contains("world_boundaries_and_places") -> "esri_labels"
            p.contains("world_imagery") || h.contains("eox.at") || h.contains("earthdata.nasa") || h.contains("wayback") -> "sat"
            h.contains("opentopomap") || p.contains("world_topo_map") -> "topo"
            else -> "osm"
        }
    }

    fun pruneCacheIfNeeded(context: Context, maxBytes: Long = 160L * 1024L * 1024L) {
        try {
            val root = File(context.applicationContext.cacheDir, "tile_cache_v$CACHE_VERSION")
            if (!root.exists()) return
            val now = System.currentTimeMillis()
            val files = root.walkTopDown().filter { it.isFile && it.name.endsWith(".tile") }.toMutableList()
            var totalSize = 0L
            val remaining = mutableListOf<File>()
            for (f in files) {
                val age = now - f.lastModified()
                if (age > TILE_TTL_MS || f.length() < 64L) {
                    runCatching { f.delete() }
                } else {
                    totalSize += f.length()
                    remaining.add(f)
                }
            }
            if (totalSize > maxBytes) {
                remaining.sortBy { it.lastModified() }
                for (f in remaining) {
                    if (totalSize <= maxBytes) break
                    val len = f.length()
                    if (runCatching { f.delete() }.getOrDefault(false)) {
                        totalSize -= len
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun isCacheable(host: String, contentType: String?, bytes: ByteArray): Boolean {
        val h = host.lowercase()
        if (h.contains("carto") || h.contains("cartocdn")) return false
        if (h !in CACHEABLE_HOSTS && !CACHEABLE_HOSTS.any { h.endsWith(".$it") }) return false
        if (bytes.size < 64) return false

        val ct = contentType?.lowercase().orEmpty()
        if (ct.contains("text/") || ct.contains("json") || ct.contains("xml") || ct.contains("html")) {
            return false
        }

        val isPng = bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isWebp = bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()

        if (!isPng && !isJpg && !isWebp) return false

        if (bytes.size < 8192) {
            val headText = String(bytes, 0, bytes.size.coerceAtMost(2048), Charsets.US_ASCII)
            if (headText.contains("API KEY REQUIRED", ignoreCase = true)) return false
        }
        return true
    }

    private fun cacheFileForUrl(context: Context, fullUrl: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(fullUrl.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val shard = digest.substring(0, 2)
        return File(tileCacheDir(context), "$shard/$digest.tile")
    }

    fun invalidateRegions() {
        overzoomMissCache.evictAll()
        synchronized(indexLock) {
            regionIndex = null
        }
        synchronized(dbLock) {
            regionDbs.values.forEach { db ->
                try {
                    db.close()
                } catch (_: Exception) {
                }
            }
            regionDbs.clear()
        }
    }

    fun hasAnyInstalledRegions(context: Context): Boolean {
        return getOrLoadIndex(context).isNotEmpty()
    }

    private fun getOrLoadIndex(context: Context): List<RegionInfo> {
        regionIndex?.let { return it }
        synchronized(indexLock) {
            regionIndex?.let { return it }
            var loaded = loadIndex(context)
            if (loaded.isEmpty()) {
                runCatching { BundledPacks.installIfNeeded(context) }
                loaded = loadIndex(context)
            }
            regionIndex = loaded
            return loaded
        }
    }

    private fun loadIndex(context: Context): List<RegionInfo> {
        val dir = RegionPackManager.dir(context)
        val files = dir.listFiles() ?: return emptyList()
        val list = mutableListOf<RegionInfo>()
        for (file in files) {
            if (!file.isFile || !file.name.endsWith(".json")) continue
            val id = file.name.removeSuffix(".json")
            if (!RegionPackManager.isValidId(id)) continue
            val dbFile = File(dir, "$id.mbtiles")
            if (!dbFile.exists() || dbFile.length() == 0L) continue
            try {
                val obj = JSONObject(file.readText())
                list.add(
                    RegionInfo(
                        id = obj.optString("id", id),
                        name = obj.optString("name", id),
                        minZ = obj.optInt("minZ", 0),
                        maxZ = obj.optInt("maxZ", 17),
                        minLat = obj.optDouble("minLat", -90.0),
                        maxLat = obj.optDouble("maxLat", 90.0),
                        minLon = obj.optDouble("minLon", -180.0),
                        maxLon = obj.optDouble("maxLon", 180.0),
                        filePath = dbFile.absolutePath,
                        format = obj.optString("format", "png")
                    )
                )
            } catch (_: Exception) {
            }
        }
        return list.sortedWith(
            compareBy<RegionInfo> { it.id == "yemen_low" }
                .thenByDescending { it.maxZ }
                .thenByDescending { it.minZ }
        )
    }

    fun tileCenter(z: Int, x: Int, y: Int): Pair<Double, Double> {
        val n = (1 shl z.coerceIn(0, 22)).toDouble()
        val lon = ((x + 0.5) / n) * 360.0 - 180.0
        val latRad = atan(sinh(PI * (1.0 - 2.0 * (y + 0.5) / n)))
        val lat = Math.toDegrees(latRad)
        return lat to lon
    }

    private fun tileBounds(z: Int, x: Int, y: Int): DoubleArray {
        val n = (1 shl z.coerceIn(0, 22)).toDouble()
        val west = (x / n) * 360.0 - 180.0
        val east = ((x + 1) / n) * 360.0 - 180.0
        val north = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y / n))))
        val south = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * (y + 1) / n))))
        return doubleArrayOf(south, north, west, east)
    }

    private val solidTilesLock = Any()
    private val solidTileCache = HashMap<String, ByteArray>(4)

    private fun solidCanvasTile(bucket: String): ByteArray {
        val key = when (bucket.lowercase()) {
            "sat", "esri_imagery", "eox", "wayback" -> "sat"
            "topo" -> "topo"
            else -> "streets"
        }
        solidTileCache[key]?.let { return it }
        synchronized(solidTilesLock) {
            solidTileCache[key]?.let { return it }
            val colorInt = when (key) {
                "sat" -> android.graphics.Color.parseColor("#111827")
                "topo" -> android.graphics.Color.parseColor("#F1F3F4")
                else -> android.graphics.Color.parseColor("#F1F3F4")
            }
            val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.RGB_565)
            bmp.eraseColor(colorInt)
            val out = ByteArrayOutputStream(1024)
            bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            bmp.recycle()
            val bytes = out.toByteArray()
            solidTileCache[key] = bytes
            return bytes
        }
    }

    fun prewarmWorldTilesIfNeeded(context: Context) {
        if (worldPrewarmStarted) return
        val appCtx = context.applicationContext
        if (!NetworkUtils.hasInternetTransport(appCtx)) return
        worldPrewarmStarted = true
        Thread {
            runCatching {
                for (b in listOf("sat", "streets")) {
                    for (z in 0..3) {
                        val n = 1 shl z
                        for (x in 0 until n) {
                            for (y in 0 until n) {
                                if (!NetworkUtils.hasInternetTransport(appCtx)) return@Thread
                                serveTileForLocalServer(appCtx, b, z, x, y, allowNetwork = true)
                            }
                        }
                    }
                }
            }
        }.apply {
            isDaemon = true
            name = "WorldTilePrewarm"
            start()
        }
    }

    private fun openOrGetDb(path: String): SQLiteDatabase? {
        synchronized(dbLock) {
            val existing = regionDbs[path]
            if (existing != null && existing.isOpen) return existing
            return try {
                val db = SQLiteDatabase.openDatabase(
                    path,
                    null,
                    SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
                )
                regionDbs[path] = db
                db
            } catch (_: Exception) {
                null
            }
        }
    }

    fun readFromRegions(context: Context, z: Int, x: Int, y: Int, includeBundledLowZoom: Boolean = true): ByteArray? {
        val index = getOrLoadIndex(context)
        if (index.isEmpty()) return null
        if (z !in 0..22) return null
        val maxCoord = 1 shl z
        if (x < 0 || x >= maxCoord || y < 0 || y >= maxCoord) return null

        val bounds = tileBounds(z, x, y)
        val tileSouth = bounds[0]
        val tileNorth = bounds[1]
        val tileWest = bounds[2]
        val tileEast = bounds[3]
        val tmsY = maxCoord - 1 - y

        for (region in index) {
            if (!includeBundledLowZoom && region.id == "yemen_low") continue
            if (z < region.minZ || z > region.maxZ) continue
            if (tileNorth < region.minLat || tileSouth > region.maxLat) continue
            if (tileEast < region.minLon || tileWest > region.maxLon) continue

            val db = openOrGetDb(region.filePath) ?: continue
            synchronized(dbLock) {
                try {
                    db.rawQuery(
                        "SELECT tile_data FROM tiles WHERE zoom_level=? AND tile_column=? AND tile_row=? LIMIT 1",
                        arrayOf(z.toString(), x.toString(), tmsY.toString())
                    ).use { cursor ->
                        if (cursor.moveToFirst()) {
                            val bytes = cursor.getBlob(0)
                            if (bytes != null && bytes.isNotEmpty()) {
                                return bytes
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
        return null
    }

    private fun readCoordCache(context: Context, bucket: String, z: Int, x: Int, y: Int): ByteArray? {
        val candidates = when (bucket) {
            "streets" -> listOf("streets", "osm")
            "osm" -> listOf("osm", "streets")
            else -> listOf(bucket)
        }
        for (b in candidates) {
            val f = File(tileCacheDir(context), "xy_cache/$b/$z/$x/$y.tile")
            if (f.exists() && f.length() >= 64L) {
                val bytes = runCatching { f.readBytes() }.getOrNull()?.takeIf { it.size >= 64 }
                if (bytes != null) return bytes
            }
        }
        return null
    }

    private fun cropAndScaleParentTile(
        parentBytes: ByteArray,
        x: Int,
        y: Int,
        dz: Int,
        useJpeg: Boolean = false
    ): ByteArray? {
        if (dz <= 0 || dz > 6) return parentBytes
        var bmp: Bitmap? = null
        var cropped: Bitmap? = null
        var scaled: Bitmap? = null
        return try {
            bmp = BitmapFactory.decodeByteArray(parentBytes, 0, parentBytes.size) ?: return null
            val compressFmt = if (useJpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG
            val compressQuality = if (useJpeg) 80 else 90
            val tilesAcross = 1 shl dz
            if (tilesAcross > bmp.width || tilesAcross > bmp.height) {
                val factor = bmp.width.coerceAtMost(bmp.height).coerceAtLeast(1)
                val shift = Integer.numberOfTrailingZeros(Integer.highestOneBit(factor)).coerceAtMost(dz)
                val grid = 1 shl shift
                val lx = (x shr (dz - shift)) and (grid - 1)
                val ly = (y shr (dz - shift)) and (grid - 1)
                val left = (lx * bmp.width) / grid
                val top = (ly * bmp.height) / grid
                val w = (bmp.width / grid).coerceAtLeast(1).coerceAtMost(bmp.width - left)
                val h = (bmp.height / grid).coerceAtLeast(1).coerceAtMost(bmp.height - top)
                cropped = Bitmap.createBitmap(bmp, left, top, w, h)
                scaled = Bitmap.createScaledBitmap(cropped, 256, 256, true)
                val out = ByteArrayOutputStream(8192)
                scaled.compress(compressFmt, compressQuality, out)
                return out.toByteArray()
            }
            val localX = x and (tilesAcross - 1)
            val localY = y and (tilesAcross - 1)
            val srcLeft = (localX * bmp.width) / tilesAcross
            val srcTop = (localY * bmp.height) / tilesAcross
            val safeW = (bmp.width / tilesAcross).coerceAtLeast(1).coerceAtMost(bmp.width - srcLeft)
            val safeH = (bmp.height / tilesAcross).coerceAtLeast(1).coerceAtMost(bmp.height - srcTop)

            cropped = Bitmap.createBitmap(bmp, srcLeft, srcTop, safeW, safeH)
            scaled = Bitmap.createScaledBitmap(cropped, 256, 256, true)
            val out = ByteArrayOutputStream(16_384)
            scaled.compress(compressFmt, compressQuality, out)
            out.toByteArray()
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { if (scaled != null && scaled !== cropped && scaled !== bmp && !scaled.isRecycled) scaled.recycle() }
            runCatching { if (cropped != null && cropped !== bmp && !cropped.isRecycled) cropped.recycle() }
            runCatching { if (bmp != null && !bmp.isRecycled) bmp.recycle() }
        }
    }

    /**
     * قراءة البلاطة بالضبط أو تكبير/قصّ أقرب بلاطة أم متاحة في الحزم أو الكاش لمنع الفراغ الأسود،
     * مع منع تمديد حزمة اليمن الأساسية (z<=9) عند التكبير العالي للشوارع (z>=12) حتى تظهر طبقات المتجهات والشوارع الحادة فوراً.
     */
    fun readWithOverZoom(
        context: Context,
        z: Int,
        x: Int,
        y: Int,
        includeBundledLowZoom: Boolean = true,
        layerBucket: String = "osm",
        allowCoordCacheFallback: Boolean = true
    ): ByteArray? {
        if (z !in 0..22) return null
        val maxCoord = 1 shl z
        if (x < 0 || x >= maxCoord || y < 0 || y >= maxCoord) return null

        // 1. مطابقة تامة (حزم المستخدم ثم كاش الإحداثيات ثم الحزمة المدمجة للمستويات المنخفضة)
        readFromRegions(context, z, x, y, includeBundledLowZoom = false)?.let { return it }
        if (allowCoordCacheFallback) {
            readCoordCache(context, layerBucket, z, x, y)?.let { return it }
        }
        if (includeBundledLowZoom && z <= 10) {
            readFromRegions(context, z, x, y, includeBundledLowZoom = true)?.let { return it }
        }

        val missKey = "$layerBucket/$z/$x/$y"
        val nowMs = System.currentTimeMillis()
        val lastMiss = overzoomMissCache.get(missKey)
        if (lastMiss != null && (nowMs - lastMiss) < OVERZOOM_MISS_TTL_MS) {
            return null
        }

        // 2. البحث في مستويات التكبير الأب (حتى 4 مستويات لتفادي البطء والتقطيع أثناء التحريك السريع)
        val isSatBucket = layerBucket == "sat"
        for (dz in 1..4) {
            val pz = z - dz
            if (pz < 0) break
            val px = x shr dz
            val py = y shr dz

            val allowLowZoomParent = includeBundledLowZoom && z <= 12 && dz <= 3
            val parentBytes = readFromRegions(context, pz, px, py, includeBundledLowZoom = false)
                ?: (if (allowCoordCacheFallback) readCoordCache(context, layerBucket, pz, px, py) else null)
                ?: (if (allowLowZoomParent) readFromRegions(context, pz, px, py, includeBundledLowZoom = true) else null)

            if (parentBytes != null) {
                cropAndScaleParentTile(parentBytes, x, y, dz, useJpeg = isSatBucket)?.let { return it }
            }
        }
        overzoomMissCache.put(missKey, nowMs)
        return null
    }

    fun mimeOf(bytes: ByteArray): String {
        if (bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) {
            return "image/png"
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return "image/jpeg"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        return "image/png"
    }

    private fun image(mime: String, bytes: ByteArray): WebResourceResponse {
        return WebResourceResponse(
            mime,
            null,
            200,
            "OK",
            mapOf(
                "Access-Control-Allow-Origin" to "*",
                "Cache-Control" to "public, max-age=604800"
            ),
            ByteArrayInputStream(bytes)
        )
    }

    private fun extractCoords(host: String, path: String): Triple<Int, Int, Int>? {
        val m1 = OSM_TILE_REGEX.matchEntire(path)
        if (m1 != null) {
            val z = m1.groupValues[1].toIntOrNull() ?: return null
            val x = m1.groupValues[2].toIntOrNull() ?: return null
            val y = m1.groupValues[3].toIntOrNull() ?: return null
            return Triple(z, x, y)
        }
        if (host.contains("arcgisonline.com") || host.contains("arcgis.com")) {
            val m2 = ESRI_ZYX_REGEX.matchEntire(path)
            if (m2 != null) {
                val z = m2.groupValues[1].toIntOrNull() ?: return null
                val y = m2.groupValues[2].toIntOrNull() ?: return null
                val x = m2.groupValues[3].toIntOrNull() ?: return null
                return Triple(z, x, y)
            }
        }
        return null
    }

    private fun persistTileToDisk(context: Context, cacheFile: File?, xyFile: File?, bytes: ByteArray) {
        listOfNotNull(cacheFile, xyFile).forEach { dest ->
            runCatching {
                dest.parentFile?.mkdirs()
                val tmp = File(dest.parentFile, "${dest.name}.tmp")
                tmp.writeBytes(bytes)
                if (dest.exists()) dest.delete()
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
            }
        }
    }

    fun intercept(context: Context, request: WebResourceRequest?): WebResourceResponse? {
        val uri = request?.url ?: return null
        val host = uri.host?.lowercase() ?: return null
        val path = uri.path ?: return null
        if (host.contains("carto") || host.contains("cartocdn")) return null

        migrateCacheIfNeeded(context)
        val coords = extractCoords(host, path)
        val bucket = layerBucket(host, path)
        val isOsmOrTopo = host.endsWith("openstreetmap.org") ||
            host.endsWith("openstreetmap.fr") ||
            host.endsWith("openstreetmap.be") ||
            host.endsWith("opentopomap.org")

        val fullUrl = uri.toString()
        val ramKey = if (coords != null) {
            "intercept_${host}_${bucket}_${coords.first}_${coords.second}_${coords.third}"
        } else {
            "intercept_url_${fullUrl.hashCode()}"
        }

        // 0. قراءة فورية من الذاكرة (Fast-Path RAM Cache) دون لمس القرص أو الشبكة
        ramTileCache.get(ramKey)?.let { cached ->
            return image(cached.first, cached.second)
        }

        // 1. أولوية مباشرة لحزم المستخدم المحلية (MBTiles) لخرائط الشوارع/التضاريس عند تطابق الزوم
        if (coords != null && isOsmOrTopo) {
            val (z, x, y) = coords
            readFromRegions(context, z, x, y, includeBundledLowZoom = false)?.let { bytes ->
                val mime = mimeOf(bytes)
                ramTileCache.put(ramKey, mime to bytes)
                return image(mime, bytes)
            }
        }

        val isCacheHost = host in CACHEABLE_HOSTS || CACHEABLE_HOSTS.any { host.endsWith(".$it") }
        if (!isCacheHost) return null

        val cacheFile = runCatching { cacheFileForUrl(context, fullUrl) }.getOrNull()
        val xyFile = coords?.let { (z, x, y) ->
            runCatching { xyCacheFile(context, bucket, z, x, y) }.getOrNull()
        }
        val hasNet = NetworkUtils.hasInternetTransport(context)
        val nowMs = System.currentTimeMillis()

        // 2. تقديم البلاطة المخبأة من القرص إذا كانت حديثة أو الجهاز أوفلاين
        var staleCachedBytes: ByteArray? = null
        if (cacheFile != null && cacheFile.exists() && cacheFile.length() >= 64L) {
            val isFresh = (nowMs - cacheFile.lastModified()) <= TILE_TTL_MS
            val cachedBytes = runCatching { cacheFile.readBytes() }.getOrNull()
            if (cachedBytes != null && isCacheable(host, null, cachedBytes)) {
                if (isFresh || !hasNet) {
                    if (xyFile != null && !xyFile.exists()) {
                        persistTileToDisk(context, null, xyFile, cachedBytes)
                    }
                    val mime = mimeOf(cachedBytes)
                    ramTileCache.put(ramKey, mime to cachedBytes)
                    return image(mime, cachedBytes)
                } else {
                    staleCachedBytes = cachedBytes
                }
            } else {
                runCatching { cacheFile.delete() }
            }
        }

        // 2.5 قراءة فورية من كاش الإحداثيات المتطابق قبل الشبكة لتسريع التصفح بين الطبقات
        if (coords != null) {
            val (z, x, y) = coords
            if (isOsmOrTopo || path.contains("World_Imagery", ignoreCase = true) || path.contains("World_Street_Map", ignoreCase = true)) {
                readCoordCache(context, bucket, z, x, y)?.let { xyBytes ->
                    if (isCacheable(host, null, xyBytes)) {
                        val mime = mimeOf(xyBytes)
                        ramTileCache.put(ramKey, mime to xyBytes)
                        return image(mime, xyBytes)
                    }
                }
            }
        }

        val isBaseVectorOrSatellite = isOsmOrTopo ||
            path.contains("World_Imagery", ignoreCase = true) ||
            path.contains("World_Street_Map", ignoreCase = true) ||
            path.contains("World_Topo_Map", ignoreCase = true) ||
            path.contains("s2cloudless", ignoreCase = true)

        // 3. عند انقطاع الإنترنت: Over-zoom من كاش الإحداثيات أو MBTiles أو حزمة اليمن المدمجة
        if (!hasNet) {
            if (coords != null && isBaseVectorOrSatellite) {
                val (z, x, y) = coords
                readWithOverZoom(
                    context = context,
                    z = z,
                    x = x,
                    y = y,
                    includeBundledLowZoom = true,
                    layerBucket = bucket,
                    allowCoordCacheFallback = true
                )?.let { bytes ->
                    val mime = mimeOf(bytes)
                    ramTileCache.put(ramKey, mime to bytes)
                    return image(mime, bytes)
                }
            }
            return null
        }

        val candidateUrls: List<String> = buildList {
            add(fullUrl)
            if (coords != null) {
                val (z, x, y) = coords
                when (bucket) {
                    "sat" -> {
                        val clarity = "https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
                        val worldImg = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
                        val eox = "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2023_3857/default/g/$z/$y/$x.jpg"
                        if (clarity != fullUrl) add(clarity)
                        if (worldImg != fullUrl) add(worldImg)
                        if (eox != fullUrl && z <= 14) add(eox)
                    }
                    "osm" -> {
                        val osmFr = "https://a.tile.openstreetmap.fr/osmfr/$z/$x/$y.png"
                        val esriSt = "https://services.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x"
                        val osmOrg = "https://tile.openstreetmap.org/$z/$x/$y.png"
                        if (esriSt != fullUrl) add(esriSt)
                        if (osmFr != fullUrl) add(osmFr)
                        if (osmOrg != fullUrl) add(osmOrg)
                    }
                    "topo" -> {
                        val esriTopo = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/$z/$y/$x"
                        if (esriTopo != fullUrl) add(esriTopo)
                    }
                }
            }
        }

        // 4. جلب سريع من الإنترنت عبر المرايا البديلة + حفظ في RAM والقرص + Over-zoom Fallback عند الفشل
        val zLevel = coords?.first ?: 5
        for (targetUrl in candidateUrls) {
            val targetHost = runCatching { URL(targetUrl).host.lowercase() }.getOrDefault(host)
            val targetCooldownUntil = hostCooldownUntilMs[targetHost] ?: 0L
            if (nowMs < targetCooldownUntil) {
                continue
            }
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = if (zLevel <= 3) 2_500 else 5_000
                    readTimeout = if (zLevel <= 3) 3_500 else 7_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "AlYemenServicesApp/1.3 (Android; OpenStreetMap)")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    if (code == 403 || code == 429 || code >= 500) {
                        hostCooldownUntilMs[targetHost] = System.currentTimeMillis() + HOST_COOLDOWN_MS
                    }
                    continue
                }
                val ct = conn.contentType
                val bytes = conn.inputStream.use { it.readBytes() }
                if (!isCacheable(targetHost, ct, bytes)) {
                    continue
                }
                hostCooldownUntilMs.remove(targetHost)
                val mime = mimeOf(bytes)
                ramTileCache.put(ramKey, mime to bytes)
                persistTileToDisk(context, cacheFile, xyFile, bytes)
                return image(mime, bytes)
            } catch (_: Exception) {
                hostCooldownUntilMs[targetHost] = System.currentTimeMillis() + HOST_COOLDOWN_MS
            } finally {
                runCatching { conn?.disconnect() }
            }
        }

        if (staleCachedBytes != null) {
            return image(mimeOf(staleCachedBytes), staleCachedBytes)
        }
        if (coords != null && isBaseVectorOrSatellite) {
            val (z, x, y) = coords
            readWithOverZoom(
                context = context,
                z = z,
                x = x,
                y = y,
                includeBundledLowZoom = true,
                layerBucket = bucket,
                allowCoordCacheFallback = true
            )?.let { oz ->
                val mime = mimeOf(oz)
                ramTileCache.put(ramKey, mime to oz)
                return image(mime, oz)
            }
        }
        return null
    }

    /**
     * يبحث عن أول حزمة MBTiles بصيغة PBF (Vector Tiles) مثبّتة محلياً لتشغيلها عبر mbtiles:// في MapLibre.
     */
    fun findInstalledVectorMbtiles(context: Context): File? {
        val index = getOrLoadIndex(context)
        for (region in index) {
            if (region.id == "yemen_low") continue
            val fmt = region.format.lowercase()
            if (fmt == "pbf" || fmt == "mvt") {
                return File(region.filePath)
            }
            val db = openOrGetDb(region.filePath) ?: continue
            val isPbf = synchronized(dbLock) {
                runCatching {
                    db.rawQuery("SELECT value FROM metadata WHERE name='format' LIMIT 1", null).use { c ->
                        if (c.moveToFirst()) c.getString(0)?.lowercase() in setOf("pbf", "mvt") else false
                    }
                }.getOrDefault(false)
            }
            if (isPbf) return File(region.filePath)
        }
        return null
    }

    /**
     * موجه البلاطات الموحد لـ LocalTileServer:
     * يقرأ من حزم MBTiles المحلية + xy_cache + خوادم غير محجوبة في اليمن (Esri / EOX / NASA GIBS / OpenTopoMap / EUMETSAT)
     * مع التمرير التدريجي Over-zoom عند انقطاع الشبكة لتفادي الشاشة السوداء تماماً.
     */
    data class LocalTilePayload(
        val mime: String,
        val bytes: ByteArray,
        val isFallback: Boolean = false
    )

    fun serveTileForLocalServer(
        context: Context,
        bucket: String,
        z: Int,
        x: Int,
        y: Int,
        gibsProduct: String = "viirs_noaa20",
        eumetLayer: String = "",
        allowNetwork: Boolean = true
    ): Pair<String, ByteArray>? =
        serveTileForLocalServerWithMeta(
            context = context,
            bucket = bucket,
            z = z,
            x = x,
            y = y,
            gibsProduct = gibsProduct,
            eumetLayer = eumetLayer,
            allowNetwork = allowNetwork
        )?.let { it.mime to it.bytes }

    fun serveTileForLocalServerWithMeta(
        context: Context,
        bucket: String,
        z: Int,
        x: Int,
        y: Int,
        gibsProduct: String = "viirs_noaa20",
        eumetLayer: String = "",
        allowNetwork: Boolean = true
    ): LocalTilePayload? {
        if (z !in 0..22) return null
        val maxCoord = 1 shl z
        if (x < 0 || x >= maxCoord || y < 0 || y >= maxCoord) return null

        migrateCacheIfNeeded(context)
        val normalizedBucket = bucket.lowercase()
        val xyBucket = when (normalizedBucket) {
            "sat", "esri_imagery", "eox", "wayback" -> "sat"
            "topo" -> "topo"
            "esri_labels" -> "esri_labels"
            "esri_roads" -> "esri_roads"
            else -> "streets"
        }
        val allowBundledLowZoom = normalizedBucket in setOf("streets", "osm", "topo", "sat")
        val ramKey = when (normalizedBucket) {
            "gibs" -> "gibs/$gibsProduct/$z/$x/$y"
            "eumet" -> "eumet/$eumetLayer/$z/$x/$y"
            else -> "$normalizedBucket/$z/$x/$y"
        }
        ramTileCache.get(ramKey)?.let { return LocalTilePayload(it.first, it.second, isFallback = false) }

        // 1) حزم المستخدم المحلية للبلاطات النقطية (تتخطى طبقات التراكب الشفافة مثل esri_labels/gibs/eumet)
        if (normalizedBucket in setOf("streets", "osm", "topo")) {
            readFromRegions(context, z, x, y, includeBundledLowZoom = false)?.let { bytes ->
                if (!isLikelyPbfOrGzipVector(bytes)) {
                    val res = mimeOf(bytes) to bytes
                    ramTileCache.put(ramKey, res)
                    return LocalTilePayload(res.first, res.second, isFallback = false)
                }
            }
        }

        // 2) الكاش الموضعي على القرص (xy_cache) — له الأولوية فوق حزمة اليمن الصغرى لإظهار العالم كاملاً عند توفره
        readCoordCache(context, xyBucket, z, x, y)?.let { bytes ->
            val res = mimeOf(bytes) to bytes
            ramTileCache.put(ramKey, res)
            return LocalTilePayload(res.first, res.second, isFallback = false)
        }

        val hasNet = allowNetwork && NetworkUtils.hasInternetTransport(context)
        if (hasNet && z <= 5) {
            prewarmWorldTilesIfNeeded(context)
        }
        val isBaseStyleBucket = allowBundledLowZoom || normalizedBucket in setOf("esri_streets", "esri_imagery", "eox", "wayback")
        if (!hasNet) {
            if (isBaseStyleBucket) {
                readWithOverZoom(
                    context = context,
                    z = z,
                    x = x,
                    y = y,
                    includeBundledLowZoom = allowBundledLowZoom || normalizedBucket in setOf("esri_imagery", "eox", "wayback"),
                    layerBucket = xyBucket,
                    allowCoordCacheFallback = true
                )?.let { bytes ->
                    if (!isLikelyPbfOrGzipVector(bytes)) {
                        val res = mimeOf(bytes) to bytes
                        ramTileCache.put(ramKey, res)
                        return LocalTilePayload(res.first, res.second, isFallback = false)
                    }
                }
                return LocalTilePayload("image/png", solidCanvasTile(normalizedBucket), isFallback = true)
            }
            return null
        }

        // 3) روابط CDNs مجانية ومرخصة وسريعة (Esri Clarity / Esri Streets / OSM)
        val urls: List<String> = when (normalizedBucket) {
            "sat", "esri_imagery" -> listOf(
                "https://clarity.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/MapServer/tile/$z/$y/$x",
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x",
                "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2023_3857/default/g/$z/$y/$x.jpg"
            )
            "streets", "osm", "esri_streets" -> {
                val osmSub = when (((x + y) and 3) % 3) {
                    0 -> "a"
                    1 -> "b"
                    else -> "c"
                }
                listOf(
                    "https://services.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/$z/$y/$x",
                    "https://$osmSub.tile.openstreetmap.fr/osmfr/$z/$x/$y.png",
                    "https://tile.openstreetmap.org/$z/$x/$y.png",
                    "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/$z/$y/$x"
                )
            }
            "topo" -> listOf(
                "https://a.tile.opentopomap.org/$z/$x/$y.png",
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/$z/$y/$x"
            )
            "eox" -> listOf(
                "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2023_3857/default/g/$z/$y/$x.jpg"
            )
            "wayback" -> listOf(
                "https://wayback.maptiles.arcgis.com/arcgis/rest/services/World_Imagery/WMTS/1.0.0/default028mm/MapServer/tile/45441/$z/$y/$x",
                "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/$z/$y/$x"
            )
            "esri_labels" -> listOf(
                "https://services.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/$z/$y/$x"
            )
            "esri_roads" -> listOf(
                "https://services.arcgisonline.com/ArcGIS/rest/services/Reference/World_Transportation/MapServer/tile/$z/$y/$x"
            )
            "gibs" -> {
                val (layerId, ext, maxGibsZ) = when (gibsProduct) {
                    "viirs_snpp" -> Triple("VIIRS_SNPP_CorrectedReflectance_TrueColor", "jpg", 9)
                    "truecolor" -> Triple("MODIS_Terra_CorrectedReflectance_TrueColor", "jpg", 9)
                    "landtemp" -> Triple("MODIS_Terra_Land_Surface_Temp_Day", "png", 7)
                    else -> Triple("VIIRS_NOAA20_CorrectedReflectance_TrueColor", "jpg", 9)
                }
                if (z > maxGibsZ) return null
                val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                    add(java.util.Calendar.DAY_OF_YEAR, -1)
                }
                val dateStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
                listOf("https://gibs.earthdata.nasa.gov/wmts/epsg3857/best/$layerId/default/$dateStr/GoogleMapsCompatible_Level$maxGibsZ/$z/$y/$x.$ext")
            }
            "eumet" -> {
                val safeLayer = if (EumetViewCatalog.isSafe(eumetLayer)) eumetLayer else return null
                val worldExtent = 20037508.342789244
                val tileSize = (2.0 * worldExtent) / maxCoord
                val minX = -worldExtent + x * tileSize
                val maxX = minX + tileSize
                val maxY = worldExtent - y * tileSize
                val minY = maxY - tileSize
                val encoded = java.net.URLEncoder.encode(safeLayer, "UTF-8")
                listOf(
                    "https://view.eumetsat.int/geoserver/ows?SERVICE=WMS&VERSION=1.1.1&REQUEST=GetMap&LAYERS=$encoded&STYLES=&FORMAT=image/png&TRANSPARENT=true&SRS=EPSG:3857&WIDTH=256&HEIGHT=256&BBOX=$minX,$minY,$maxX,$maxY"
                )
            }
            else -> emptyList()
        }

        val nowMs = System.currentTimeMillis()
        for (targetUrl in urls) {
            val cacheFile = runCatching { cacheFileForUrl(context, targetUrl) }.getOrNull()
            if (cacheFile != null && cacheFile.exists() && cacheFile.length() >= 64L &&
                (nowMs - cacheFile.lastModified()) <= TILE_TTL_MS
            ) {
                val cached = runCatching { cacheFile.readBytes() }.getOrNull()
                if (cached != null && cached.size >= 64) {
                    val xyFile = runCatching { xyCacheFile(context, xyBucket, z, x, y) }.getOrNull()
                    if (xyFile != null && !xyFile.exists()) {
                        persistTileToDisk(context, null, xyFile, cached)
                    }
                    val res = mimeOf(cached) to cached
                    ramTileCache.put(ramKey, res)
                    return LocalTilePayload(res.first, res.second, isFallback = false)
                }
            }

            val host = runCatching { URL(targetUrl).host.lowercase() }.getOrDefault("")
            val cooldownUntil = hostCooldownUntilMs[host] ?: 0L
            if (host.isNotEmpty() && nowMs < cooldownUntil) {
                continue
            }

            var conn: HttpURLConnection? = null
            try {
                conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = if (z <= 3) 1_100 else 1_600
                    readTimeout = if (z <= 3) 1_500 else 2_200
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "AlYemenServicesApp/1.2 (Android; MapLibre)")
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val ct = conn.contentType
                    val maxTileBytes = 5 * 1024 * 1024
                    val baos = java.io.ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var totalRead = 0
                    var oversized = false
                    conn.inputStream.use { ins ->
                        while (true) {
                            val n = ins.read(buf)
                            if (n <= 0) break
                            totalRead += n
                            if (totalRead > maxTileBytes) {
                                oversized = true
                                break
                            }
                            baos.write(buf, 0, n)
                        }
                    }
                    if (oversized) continue
                    val bytes = baos.toByteArray()
                    val validImage = isImagePayload(ct, bytes)
                    if (validImage && (host in CACHEABLE_HOSTS || normalizedBucket in setOf("gibs", "eumet"))) {
                        hostCooldownUntilMs.remove(host)
                        val xyFile = if (normalizedBucket !in setOf("gibs", "eumet")) {
                            runCatching { xyCacheFile(context, xyBucket, z, x, y) }.getOrNull()
                        } else null
                        persistTileToDisk(context, cacheFile, xyFile, bytes)
                        val res = mimeOf(bytes) to bytes
                        ramTileCache.put(ramKey, res)
                        return LocalTilePayload(res.first, res.second, isFallback = false)
                    } else if (validImage) {
                        hostCooldownUntilMs.remove(host)
                        val res = mimeOf(bytes) to bytes
                        ramTileCache.put(ramKey, res)
                        return LocalTilePayload(res.first, res.second, isFallback = false)
                    }
                } else if (code == 403 || code == 429 || code >= 500) {
                    if (host.isNotEmpty()) {
                        hostCooldownUntilMs[host] = System.currentTimeMillis() + HOST_COOLDOWN_MS
                    }
                }
            } catch (_: Exception) {
                if (host.isNotEmpty()) {
                    hostCooldownUntilMs[host] = System.currentTimeMillis() + HOST_COOLDOWN_MS
                }
            } finally {
                runCatching { conn?.disconnect() }
            }
        }

        if (isBaseStyleBucket) {
            readWithOverZoom(
                context = context,
                z = z,
                x = x,
                y = y,
                includeBundledLowZoom = allowBundledLowZoom || normalizedBucket in setOf("esri_imagery", "eox", "wayback"),
                layerBucket = xyBucket,
                allowCoordCacheFallback = true
            )?.let { bytes ->
                if (!isLikelyPbfOrGzipVector(bytes)) {
                    val res = mimeOf(bytes) to bytes
                    ramTileCache.put(ramKey, res)
                    return LocalTilePayload(res.first, res.second, isFallback = false)
                }
            }
            return LocalTilePayload("image/png", solidCanvasTile(normalizedBucket), isFallback = true)
        }
        return null
    }

    private fun isLikelyPbfOrGzipVector(bytes: ByteArray): Boolean {
        if (bytes.size >= 2 && bytes[0] == 0x1F.toByte() && bytes[1] == 0x8B.toByte()) return true
        return !isImagePayload(null, bytes)
    }

    private fun isImagePayload(contentType: String?, bytes: ByteArray): Boolean {
        if (bytes.size < 64) return false
        val ct = contentType?.lowercase().orEmpty()
        if (ct.contains("text/") || ct.contains("json") || ct.contains("xml") || ct.contains("html")) {
            return false
        }
        val isPng = bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isJpg = bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()
        val isWebp = bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        return isPng || isJpg || isWebp
    }
}
