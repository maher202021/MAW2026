package com.serviseyem.utils

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.sinh

/**
 * مستورد موحد ذكي لجميع حزم الخرائط والملاحة والأماكن من ذاكرة الهاتف:
 * - خرائط البلاطات (.mbtiles)
 * - أرشيف التوجيه أوفلاين (valhalla_tiles.tar)
 * - قاعدة الأماكن للبحث بلا نت (places.db)
 * - الحزم المضغوطة (.zip) المحتوية على أي مما سبق أو مجلدات z/x/y.png|jpg|webp
 */
object UnifiedOfflineImporter {

    private const val MIN_TAR_BYTES = 2_000_000L
    private val XYZ_ENTRY_REGEX = Regex("(?:^|.+/)(\\d{1,2})/(\\d+)/(\\d+)\\.(png|jpg|jpeg|webp)$", RegexOption.IGNORE_CASE)

    data class ImportOutcome(
        val installedMbtiles: InstalledRegionMarker? = null,
        val installedValhallaTar: Boolean = false,
        val installedPlacesCount: Long = 0L,
        val summaryMessage: String
    )

    private fun queryDisplayName(context: Context, uri: Uri): String {
        val fromProvider = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull().orEmpty()
        return fromProvider.ifBlank { uri.lastPathSegment.orEmpty() }
    }

    private fun hasValidTarChecksum(header: ByteArray): Boolean {
        if (header.size < 512) return false
        val hasUstar = String(header.copyOfRange(257, 262), Charsets.US_ASCII) == "ustar"
        if (hasUstar) return true
        // التحقق من مجموع الترويسة القياسي لملفات TAR حتى لو اختلفت الترويسة
        val chkField = String(header.copyOfRange(148, 156), Charsets.US_ASCII)
            .trim { it <= ' ' || it == '\u0000' }
        val expectedSum = chkField.toIntOrNull(8) ?: return false
        var sum = 0
        for (i in 0 until 512) {
            val b = if (i in 148..155) 32 else (header[i].toInt() and 0xFF)
            sum += b
        }
        return sum == expectedSum && expectedSum > 0
    }

    private fun sqliteHasTable(file: File, tableName: String): Boolean {
        var db: SQLiteDatabase? = null
        return try {
            db = SQLiteDatabase.openDatabase(
                file.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
            db.rawQuery(
                "SELECT name FROM sqlite_master WHERE type='table' AND name=? LIMIT 1",
                arrayOf(tableName)
            ).use { it.moveToFirst() }
        } catch (_: Exception) {
            false
        } finally {
            runCatching { db?.close() }
        }
    }

    private fun installMbtilesFile(
        appCtx: Context,
        mbtilesSrc: File,
        hintName: String
    ): InstalledRegionMarker {
        if (!RegionPackManager.looksLikeMbtiles(mbtilesSrc)) {
            throw IOException("ملف MBTiles غير صالح أو لا يحتوي على جدول tiles")
        }

        var metaName = ""
        var minZ = 0
        var maxZ = 17
        var minLat = -85.0
        var maxLat = 85.0
        var minLon = -180.0
        var maxLon = 180.0
        var format = "png"
        var version = 1
        var foundMinZ = false
        var foundMaxZ = false

        var db: SQLiteDatabase? = null
        try {
            db = SQLiteDatabase.openDatabase(
                mbtilesSrc.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            )
            runCatching {
                db.rawQuery("SELECT name, value FROM metadata", null).use { c ->
                    while (c.moveToNext()) {
                        val k = c.getString(0)?.lowercase().orEmpty()
                        val v = c.getString(1)?.trim().orEmpty()
                        when (k) {
                            "name" -> if (v.isNotBlank()) metaName = v
                            "format" -> if (v.isNotBlank()) format = v
                            "version" -> v.toIntOrNull()?.let { version = it }
                            "minzoom" -> v.toIntOrNull()?.let { minZ = it; foundMinZ = true }
                            "maxzoom" -> v.toIntOrNull()?.let { maxZ = it; foundMaxZ = true }
                            "bounds" -> {
                                val parts = v.split(',').mapNotNull { it.trim().toDoubleOrNull() }
                                if (parts.size == 4) {
                                    minLon = parts[0]
                                    minLat = parts[1]
                                    maxLon = parts[2]
                                    maxLat = parts[3]
                                }
                            }
                        }
                    }
                }
            }
            if (!foundMinZ || !foundMaxZ) {
                runCatching {
                    db.rawQuery("SELECT MIN(zoom_level), MAX(zoom_level) FROM tiles", null).use { c ->
                        if (c.moveToFirst()) {
                            if (!foundMinZ && !c.isNull(0)) minZ = c.getInt(0)
                            if (!foundMaxZ && !c.isNull(1)) maxZ = c.getInt(1)
                        }
                    }
                }
            }
        } finally {
            runCatching { db?.close() }
        }

        val finalName = metaName.ifBlank {
            hintName.replace(Regex("\\.(mbtiles|sqlite|db|zip)$", RegexOption.IGNORE_CASE), "")
                .ifBlank { "خريطة محلية (${System.currentTimeMillis() % 10000})" }
        }
        val ascii = finalName.lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_')
            .take(24)
        val hash = (hintName + "_" + System.currentTimeMillis()).hashCode().toUInt().toString(36).take(6)
        val id = (if (ascii.isNotBlank()) "local_${ascii}_$hash" else "local_$hash").take(48)
        val targetFile = RegionPackManager.mbtilesFile(appCtx, id)

        OfflineTileInterceptor.invalidateRegions()
        if (targetFile.exists()) targetFile.delete()
        if (!mbtilesSrc.renameTo(targetFile)) {
            mbtilesSrc.copyTo(targetFile, overwrite = true)
            mbtilesSrc.delete()
        }

        val sizeMb = (targetFile.length() / (1024L * 1024L)).coerceAtLeast(1L)
        RegionPackManager.writeMarker(
            context = appCtx,
            id = id,
            name = finalName,
            minZ = minZ,
            maxZ = maxZ,
            minLat = minLat,
            maxLat = maxLat,
            minLon = minLon,
            maxLon = maxLon,
            format = format,
            version = version,
            sizeMb = sizeMb
        )
        OfflineTileInterceptor.invalidateRegions()

        return InstalledRegionMarker(
            id = id,
            name = finalName,
            sizeMb = sizeMb,
            minZoom = minZ,
            maxZoom = maxZ,
            minLat = minLat,
            maxLat = maxLat,
            minLon = minLon,
            maxLon = maxLon,
            format = format,
            version = version
        )
    }

    private fun tileLatLonCorner(z: Int, x: Int, y: Int): Pair<Double, Double> {
        val n = (1 shl z.coerceIn(0, 22)).toDouble()
        val lon = (x.toDouble() / n) * 360.0 - 180.0
        val latRad = atan(sinh(PI * (1.0 - 2.0 * y.toDouble() / n)))
        return Math.toDegrees(latRad) to lon
    }

    suspend fun importUri(
        context: Context,
        uri: Uri,
        onProgress: (Float, String) -> Unit = { _, _ -> }
    ): Result<ImportOutcome> = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val workDir = File(appCtx.filesDir, "unified_import_${System.currentTimeMillis()}").apply { mkdirs() }
        val copied = File(workDir, "picked_source")
        try {
            val cr = appCtx.contentResolver
            val displayName = queryDisplayName(appCtx, uri)
            val fileSize = runCatching { cr.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L }.getOrDefault(-1L)

            onProgress(0.06f, "جاري قراءة الملف من ذاكرة الهاتف ($displayName)...")
            val input = cr.openInputStream(uri)
                ?: return@withContext Result.failure(IOException("تعذر الوصول إلى الملف المختار"))

            var totalCopied = 0L
            input.use { stream ->
                FileOutputStream(copied).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val read = stream.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        totalCopied += read
                        if (totalCopied % (1024L * 1024L) < 64L * 1024L) {
                            val pct = if (fileSize > 0L) {
                                (0.08f + 0.42f * (totalCopied.toFloat() / fileSize.toFloat())).coerceIn(0.08f, 0.50f)
                            } else 0.30f
                            val mb = (totalCopied / (1024L * 1024L)).coerceAtLeast(1L)
                            onProgress(pct, "جاري نسخ الحزمة ($mb م.ب)...")
                        }
                    }
                    out.fd.sync()
                }
            }

            if (!copied.exists() || copied.length() < 100L) {
                throw IOException("الملف المختار فارغ أو تالف")
            }

            val header = ByteArray(512.coerceAtMost(copied.length().toInt()))
            FileInputStream(copied).use { it.read(header) }

            val isZip = header.size >= 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
            val isSqlite = header.size >= 15 && String(header.copyOfRange(0, 15), Charsets.US_ASCII) == "SQLite format 3"
            val isTar = hasValidTarChecksum(header) || displayName.endsWith(".tar", ignoreCase = true)

            if (isSqlite) {
                onProgress(0.75f, "جاري فحص قاعدة البيانات وتثبيتها...")
                if (sqliteHasTable(copied, "tiles")) {
                    val marker = installMbtilesFile(appCtx, copied, displayName)
                    val msg = "تم تثبيت خريطة المناطق \"${marker.name}\" (${marker.sizeMb} م.ب) بنجاح ✓"
                    onProgress(1f, msg)
                    return@withContext Result.success(ImportOutcome(installedMbtiles = marker, summaryMessage = msg))
                }
                if (sqliteHasTable(copied, "places")) {
                    val count = PlacesDbDownloader.validateAndInstallPlacesDb(appCtx, copied)
                    val msg = "تم استيراد قاعدة الأماكن بنجاح ✓ ($count مكان ومَعلم)"
                    onProgress(1f, msg)
                    return@withContext Result.success(ImportOutcome(installedPlacesCount = count, summaryMessage = msg))
                }
                throw IOException("ملف قاعدة البيانات المختار لا يحتوي على جدول tiles أو places")
            }

            if (isTar) {
                onProgress(0.78f, "جاري تفعيل ملف التوجيه الأوفلاين (valhalla_tiles.tar)...")
                if (copied.length() < MIN_TAR_BYTES) {
                    throw IOException("حجم ملف الـ TAR غير مكتمل (${copied.length() / (1024 * 1024)} MB) — يجب ألا يقل عن 2 ميجابايت")
                }
                ValhallaDownloadManager.promoteInstalledArchive(
                    context = appCtx,
                    stagingArchive = copied,
                    targetArchive = ValhallaDownloadManager.getTilesArchive(appCtx),
                    marker = ValhallaDownloadManager.getMarkerFile(appCtx)
                )
                val mb = ValhallaDownloadManager.getInstalledSizeMb(appCtx)
                val msg = "تم تثبيت وتفعيل مسارات الملاحة الأوفلاين (.tar) بنجاح ✓ ($mb م.ب)"
                onProgress(1f, msg)
                return@withContext Result.success(ImportOutcome(installedValhallaTar = true, summaryMessage = msg))
            }

            if (isZip) {
                onProgress(0.58f, "جاري فك ضغط وفحص محتويات ملف ZIP...")
                var largestTar: File? = null
                var extractedMbtiles: File? = null
                var extractedPlacesDb: File? = null
                var xyzTilesDbFile: File? = null
                var xyzDb: SQLiteDatabase? = null
                var xyzCount = 0
                var xyzMinZ = 22
                var xyzMaxZ = 0
                var xyzMinLat = 90.0
                var xyzMaxLat = -90.0
                var xyzMinLon = 180.0
                var xyzMaxLon = -180.0
                var xyzFormat = "png"

                val buf = ByteArray(32 * 1024)
                try {
                    ZipInputStream(copied.inputStream().buffered()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            if (!entry.isDirectory) {
                                val maxArchiveEntryBytes = 1024L * 1024L * 1024L // 1 GB safety cap
                                val entryName = entry.name
                                val baseName = entryName.substringAfterLast('/')
                                when {
                                    entryName.endsWith(".tar", ignoreCase = true) || baseName == "valhalla_tiles.tar" -> {
                                        val cand = File(workDir, "cand_${System.nanoTime()}.tar")
                                        var written = 0L
                                        FileOutputStream(cand).use { fos ->
                                            var len: Int
                                            while (zis.read(buf).also { len = it } > 0) {
                                                written += len
                                                if (written > maxArchiveEntryBytes) {
                                                    throw java.io.IOException("تجاوز الملف المضغوط الحد الأقصى المسموح به (1GB)")
                                                }
                                                fos.write(buf, 0, len)
                                            }
                                            fos.fd.sync()
                                        }
                                        if (cand.length() > (largestTar?.length() ?: 0L)) {
                                            largestTar?.delete()
                                            largestTar = cand
                                        } else {
                                            cand.delete()
                                        }
                                    }
                                    entryName.endsWith(".mbtiles", ignoreCase = true) -> {
                                        val cand = File(workDir, "cand_${System.nanoTime()}.mbtiles")
                                        var written = 0L
                                        FileOutputStream(cand).use { fos ->
                                            var len: Int
                                            while (zis.read(buf).also { len = it } > 0) {
                                                written += len
                                                if (written > maxArchiveEntryBytes) {
                                                    throw java.io.IOException("تجاوز الملف المضغوط الحد الأقصى المسموح به (1GB)")
                                                }
                                                fos.write(buf, 0, len)
                                            }
                                            fos.fd.sync()
                                        }
                                        if (RegionPackManager.looksLikeMbtiles(cand)) {
                                            extractedMbtiles?.delete()
                                            extractedMbtiles = cand
                                        } else {
                                            cand.delete()
                                        }
                                    }
                                    baseName == "places.db" || entryName.endsWith(".db", ignoreCase = true) || entryName.endsWith(".sqlite", ignoreCase = true) -> {
                                        val cand = File(workDir, "cand_${System.nanoTime()}.db")
                                        var written = 0L
                                        FileOutputStream(cand).use { fos ->
                                            var len: Int
                                            while (zis.read(buf).also { len = it } > 0) {
                                                written += len
                                                if (written > maxArchiveEntryBytes) {
                                                    throw java.io.IOException("تجاوز الملف المضغوط الحد الأقصى المسموح به (1GB)")
                                                }
                                                fos.write(buf, 0, len)
                                            }
                                            fos.fd.sync()
                                        }
                                        if (sqliteHasTable(cand, "tiles")) {
                                            extractedMbtiles?.delete()
                                            extractedMbtiles = cand
                                        } else if (sqliteHasTable(cand, "places")) {
                                            extractedPlacesDb?.delete()
                                            extractedPlacesDb = cand
                                        } else {
                                            cand.delete()
                                        }
                                    }
                                    else -> {
                                        val m = XYZ_ENTRY_REGEX.matchEntire(entryName)
                                        if (m != null && extractedMbtiles == null) {
                                            val z = m.groupValues[1].toIntOrNull()
                                            val x = m.groupValues[2].toIntOrNull()
                                            val y = m.groupValues[3].toIntOrNull()
                                            val ext = m.groupValues[4].lowercase()
                                            if (z != null && x != null && y != null && z in 0..21) {
                                                val maxC = 1 shl z
                                                if (x in 0 until maxC && y in 0 until maxC) {
                                                    val activeDb = xyzDb ?: run {
                                                        val f = File(workDir, "xyz_packed.mbtiles")
                                                        xyzTilesDbFile = f
                                                        val db = SQLiteDatabase.openOrCreateDatabase(f, null)
                                                        db.execSQL("CREATE TABLE IF NOT EXISTS metadata (name TEXT, value TEXT)")
                                                        db.execSQL("CREATE TABLE IF NOT EXISTS tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
                                                        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS tile_index ON tiles (zoom_level, tile_column, tile_row)")
                                                        db.beginTransaction()
                                                        xyzDb = db
                                                        xyzFormat = if (ext == "jpeg") "jpg" else ext
                                                        db
                                                    }
                                                    val maxTileBytes = 2 * 1024 * 1024
                                                    val baos = java.io.ByteArrayOutputStream()
                                                    var tileTotal = 0
                                                    var readLen: Int
                                                    var oversized = false
                                                    while (zis.read(buf).also { readLen = it } > 0) {
                                                        tileTotal += readLen
                                                        if (tileTotal > maxTileBytes) {
                                                            oversized = true
                                                            break
                                                        }
                                                        baos.write(buf, 0, readLen)
                                                    }
                                                    val tileBytes = if (oversized) ByteArray(0) else baos.toByteArray()
                                                    if (tileBytes.size >= 64) {
                                                        val tmsY = maxC - 1 - y
                                                        val stmt = activeDb.compileStatement(
                                                            "INSERT OR REPLACE INTO tiles (zoom_level, tile_column, tile_row, tile_data) VALUES (?, ?, ?, ?)"
                                                        )
                                                        stmt.bindLong(1, z.toLong())
                                                        stmt.bindLong(2, x.toLong())
                                                        stmt.bindLong(3, tmsY.toLong())
                                                        stmt.bindBlob(4, tileBytes)
                                                        stmt.executeInsert()
                                                        stmt.close()

                                                        xyzCount++
                                                        if (z < xyzMinZ) xyzMinZ = z
                                                        if (z > xyzMaxZ) xyzMaxZ = z
                                                        val (nwLat, nwLon) = tileLatLonCorner(z, x, y)
                                                        val (seLat, seLon) = tileLatLonCorner(z, x + 1, y + 1)
                                                        if (seLat < xyzMinLat) xyzMinLat = seLat
                                                        if (nwLat > xyzMaxLat) xyzMaxLat = nwLat
                                                        if (nwLon < xyzMinLon) xyzMinLon = nwLon
                                                        if (seLon > xyzMaxLon) xyzMaxLon = seLon
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }

                    xyzDb?.let { db ->
                        val insertMeta = db.compileStatement("INSERT INTO metadata (name, value) VALUES (?, ?)")
                        fun putMeta(k: String, v: String) {
                            insertMeta.clearBindings()
                            insertMeta.bindString(1, k)
                            insertMeta.bindString(2, v)
                            insertMeta.executeInsert()
                        }
                        if (xyzCount > 0) {
                            putMeta("name", displayName.removeSuffix(".zip").ifBlank { "خريطة بلاطات مستوردة" })
                            putMeta("format", xyzFormat)
                            putMeta("minzoom", xyzMinZ.toString())
                            putMeta("maxzoom", xyzMaxZ.toString())
                            putMeta("bounds", "$xyzMinLon,$xyzMinLat,$xyzMaxLon,$xyzMaxLat")
                        }
                        insertMeta.close()
                        db.setTransactionSuccessful()
                        db.endTransaction()
                        db.close()
                        xyzDb = null
                    }
                } finally {
                    runCatching {
                        xyzDb?.let {
                            if (it.inTransaction()) it.endTransaction()
                            it.close()
                        }
                    }
                }

                val packedDbFile = xyzTilesDbFile
                if (extractedMbtiles == null && xyzCount > 0 && packedDbFile != null && packedDbFile.exists()) {
                    extractedMbtiles = packedDbFile
                }

                onProgress(0.85f, "جاري تفعيل الحزم المستخرجة داخل التطبيق...")
                var outMarker: InstalledRegionMarker? = null
                var outTar = false
                var outPlaces = 0L
                val parts = mutableListOf<String>()

                largestTar?.let { tarFile ->
                    if (tarFile.length() >= MIN_TAR_BYTES) {
                        ValhallaDownloadManager.promoteInstalledArchive(
                            context = appCtx,
                            stagingArchive = tarFile,
                            targetArchive = ValhallaDownloadManager.getTilesArchive(appCtx),
                            marker = ValhallaDownloadManager.getMarkerFile(appCtx)
                        )
                        val mb = ValhallaDownloadManager.getInstalledSizeMb(appCtx)
                        outTar = true
                        parts.add("مسارات الملاحة (.tar • $mb م.ب)")
                    } else {
                        tarFile.delete()
                    }
                }

                extractedMbtiles?.let { mbFile ->
                    val marker = installMbtilesFile(appCtx, mbFile, displayName)
                    outMarker = marker
                    parts.add("خريطة المناطق \"${marker.name}\" (${marker.sizeMb} م.ب)")
                }

                extractedPlacesDb?.let { dbFile ->
                    val count = PlacesDbDownloader.validateAndInstallPlacesDb(appCtx, dbFile)
                    outPlaces = count
                    parts.add("قاعدة الأماكن ($count معلم)")
                }

                if (parts.isEmpty()) {
                    throw IOException("ملف ZIP المختار لا يحتوي على .mbtiles أو valhalla_tiles.tar أو places.db أو مجلد بلاطات z/x/y")
                }

                val summary = "تم استيراد وتفعيل: ${parts.joinToString(" + ")} ✓"
                onProgress(1f, summary)
                return@withContext Result.success(
                    ImportOutcome(
                        installedMbtiles = outMarker,
                        installedValhallaTar = outTar,
                        installedPlacesCount = outPlaces,
                        summaryMessage = summary
                    )
                )
            }

            throw IOException("صيغة الملف غير مدعومة ($displayName). يدعم التطبيق: .mbtiles أو .tar أو .zip أو places.db")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { workDir.deleteRecursively() }
        }
    }
}
