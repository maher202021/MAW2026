package com.serviseyem.ui.screens.map.engine

import android.content.Context
import android.graphics.Bitmap
import com.serviseyem.utils.LocalTileServer
import com.serviseyem.utils.NetworkUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.maplibre.android.maps.Style
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * مساعد بناء أنماط MapLibre ومزامنة الشارات العربية عالية الدقة (100% بدون قيود خطوط الشبكة).
 */
object MapLibreStyleHelper {

    private const val OFM_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    private const val OFM_CACHE_TTL_MS = 3L * 24L * 60L * 60L * 1000L

    fun buildBaseStyleJson(context: Context, backgroundHex: String = "#E8ECEF"): String {
        val glyphs = LocalTileServer.fontsUrlTemplate(context)
        return JSONObject().apply {
            put("version", 8)
            put("name", "AlYemenNative")
            put("glyphs", glyphs)
            put("sources", JSONObject())
            put(
                "layers",
                org.json.JSONArray().put(
                    JSONObject().apply {
                        put("id", "bg-base")
                        put("type", "background")
                        put("paint", JSONObject().put("background-color", backgroundHex))
                    }
                )
            )
        }.toString()
    }

    /**
     * يحمّل نمط OpenFreeMap Liberty المتجهي (مشابه لخرائط جوجل مع مباني 3D) من الكاش أو الشبكة
     * بمهلة قصيرة (1.8 ثانية)، ويعود تلقائياً للنمط المحلي عند عدم توفره أو انقطاع الشبكة.
     */
    suspend fun loadCleanStreetsStyleJsonOrNull(context: Context): String? = withContext(Dispatchers.IO) {
        val cacheFile = File(context.cacheDir, "ofm_liberty_style_v1.json")
        if (cacheFile.exists() && cacheFile.length() > 500L &&
            (System.currentTimeMillis() - cacheFile.lastModified()) < OFM_CACHE_TTL_MS
        ) {
            val cached = runCatching { cacheFile.readText() }.getOrNull()
            if (!cached.isNullOrBlank() && cached.contains("\"layers\"")) {
                return@withContext cached
            }
        }
        if (!NetworkUtils.hasInternetTransport(context)) {
            return@withContext runCatching { cacheFile.takeIf { it.exists() }?.readText() }.getOrNull()
        }
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(OFM_STYLE_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 1_800
                readTimeout = 2_200
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "AlYemenServicesApp/1.2 (Android; MapLibre)")
            }
            if (conn.responseCode in 200..299) {
                val json = conn.inputStream.bufferedReader().use { it.readText() }
                if (json.contains("\"layers\"") && json.contains("\"sources\"")) {
                    runCatching { cacheFile.writeText(json) }
                    return@withContext json
                }
            }
            runCatching { cacheFile.takeIf { it.exists() }?.readText() }.getOrNull()
        } catch (_: Throwable) {
            runCatching { cacheFile.takeIf { it.exists() }?.readText() }.getOrNull()
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    /**
     * يولّد شارات نصية عربية كصور (Bitmap) ويضيف خاصية "labelImg" لكل ميزة GeoJSON لضمان ظهور
     * أسماء المستشفيات، الجولات، المساجد، الشوارع، والمحلات بحروف متصلة واضحة أونلاين وأوفلاين.
     */
    fun attachLabelBadges(
        context: Context,
        fc: FeatureCollection,
        textColorHex: String = "#0F172A",
        haloColorHex: String = "#FFFFFF",
        fontSizeSp: Float = 11f,
        maxBadges: Int = 110,
        pillStyle: Boolean = false,
        pillBorderHex: String = "#38BDF8"
    ): Pair<FeatureCollection, Map<String, Bitmap>> {
        val features = fc.features().orEmpty()
        val bitmaps = LinkedHashMap<String, Bitmap>(features.size.coerceAtMost(maxBadges))
        val out = ArrayList<Feature>(features.size)
        val suffix = when {
            pillStyle -> "P"
            haloColorHex.equals("#FFFFFF", ignoreCase = true) -> "L"
            else -> "D"
        }

        features.forEachIndexed { idx, feat ->
            val name = feat.getStringProperty("name")?.trim().orEmpty()
            if (name.isNotBlank() && bitmaps.size < maxBadges) {
                val badgeId = "lbl_${suffix}_${name.hashCode() and 0x7FFFFFFF}"
                if (!bitmaps.containsKey(badgeId)) {
                    if (pillStyle) {
                        bitmaps[badgeId] = MapLibreIconAtlas.drawPillBadge(
                            context = context,
                            label = name,
                            bgColorHex = "#0F172A",
                            textColorHex = "#F8FAFC",
                            borderColorHex = pillBorderHex,
                            fontSizeSp = fontSizeSp
                        )
                    } else {
                        val itemColor = when {
                            suffix == "D" -> "#F8FAFC"
                            feat.getStringProperty("icon") == MapLibreIconAtlas.ICON_MEDICAL -> "#B91C1C"
                            feat.getStringProperty("icon") == MapLibreIconAtlas.ICON_MOSQUE -> "#047857"
                            feat.getStringProperty("icon") == MapLibreIconAtlas.ICON_STORE -> "#0369A1"
                            feat.getStringProperty("icon") == MapLibreIconAtlas.ICON_PROVIDER -> "#1D4ED8"
                            feat.getStringProperty("icon") == MapLibreIconAtlas.ICON_ROUNDABOUT -> "#B45309"
                            else -> textColorHex
                        }
                        bitmaps[badgeId] = MapLibreIconAtlas.drawLabelBadge(
                            context = context,
                            label = name,
                            textColorHex = itemColor,
                            haloColorHex = haloColorHex,
                            fontSizeSp = fontSizeSp
                        )
                    }
                }
                feat.addStringProperty("labelImg", badgeId)
            }
            if (idx < 500) out.add(feat)
        }
        return FeatureCollection.fromFeatures(out) to bitmaps
    }

    /**
     * يحوّل GeoJSON الشوارع إلى نقاط منتصف الشوارع لعرض أسماء الشوارع بوضوح على الخريطة.
     */
    fun buildRoadMidpointsGeoJson(
        context: Context,
        roadsFc: FeatureCollection,
        darkMode: Boolean
    ): Pair<FeatureCollection, Map<String, Bitmap>> {
        val list = roadsFc.features().orEmpty()
        val pts = ArrayList<Feature>(list.size)
        val bitmaps = LinkedHashMap<String, Bitmap>(list.size)
        val textCol = if (darkMode) "#E2E8F0" else "#334155"
        val haloCol = if (darkMode) "#0F172A" else "#FFFFFF"

        list.forEach { feat ->
            val name = feat.getStringProperty("name")?.trim().orEmpty()
            val geom = feat.geometry() as? LineString ?: return@forEach
            val coords = geom.coordinates()
            if (coords.isEmpty() || name.isBlank()) return@forEach
            val mid = coords[coords.size / 2]
            val badgeId = "rd_${if (darkMode) "D" else "L"}_${name.hashCode() and 0x7FFFFFFF}"
            if (!bitmaps.containsKey(badgeId)) {
                bitmaps[badgeId] = MapLibreIconAtlas.drawLabelBadge(
                    context = context,
                    label = name,
                    textColorHex = textCol,
                    haloColorHex = haloCol,
                    fontSizeSp = 10.5f
                )
            }
            pts.add(
                Feature.fromGeometry(Point.fromLngLat(mid.longitude(), mid.latitude())).apply {
                    addStringProperty("name", name)
                    addStringProperty("labelImg", badgeId)
                }
            )
        }
        return FeatureCollection.fromFeatures(pts) to bitmaps
    }

    fun registerBitmaps(style: Style, bitmaps: Map<String, Bitmap>) {
        bitmaps.forEach { (id, bmp) ->
            if (style.getImage(id) == null && !bmp.isRecycled) {
                style.addImage(id, bmp)
            }
        }
    }
}
