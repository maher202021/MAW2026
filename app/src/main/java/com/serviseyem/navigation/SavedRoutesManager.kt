package com.serviseyem.navigation

import android.content.Context
import android.content.Intent
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * 💾 SavedRoutesManager
 * يحفظ مسارات الرحلة محلياً بصيغة JSON للعمل لاحقاً بدون إنترنت تماماً،
 * ويوفر مشاركة احترافية عبر واتساب وتليجرام ومشاركة النظام.
 */
object SavedRoutesManager {
    private const val FILE_NAME = "saved_routes_offline.json"

    private fun storageFile(context: Context): File = File(context.filesDir, FILE_NAME)

    @Synchronized
    fun listSavedRoutes(context: Context): List<SavedRouteRecord> {
        val file = storageFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            val out = ArrayList<SavedRouteRecord>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val ptsArr = obj.optJSONArray("points") ?: JSONArray()
                val points = ArrayList<RoutePoint>(ptsArr.length())
                for (p in 0 until ptsArr.length()) {
                    val pair = ptsArr.optJSONArray(p) ?: continue
                    if (pair.length() >= 2) {
                        points.add(RoutePoint(pair.getDouble(0), pair.getDouble(1)))
                    }
                }
                val instArr = obj.optJSONArray("instructions") ?: JSONArray()
                val instructions = ArrayList<NavigationInstruction>(instArr.length())
                for (k in 0 until instArr.length()) {
                    val io = instArr.optJSONObject(k) ?: continue
                    val mType = runCatching {
                        ManeuverType.valueOf(io.optString("maneuverType", "STRAIGHT"))
                    }.getOrDefault(ManeuverType.STRAIGHT)
                    instructions.add(
                        NavigationInstruction(
                            text = io.optString("text", "تابع السير"),
                            maneuverType = mType,
                            distanceRemaining = io.optDouble("distanceRemaining", 0.0),
                            segmentDistance = io.optDouble("segmentDistance", 0.0),
                            streetName = io.optString("streetName", ""),
                            maneuverLat = io.optDouble("maneuverLat", 0.0),
                            maneuverLon = io.optDouble("maneuverLon", 0.0),
                            shapeIndex = io.optInt("shapeIndex", 0)
                        )
                    )
                }
                val mode = runCatching {
                    TravelMode.valueOf(obj.optString("travelMode", TravelMode.CAR.name))
                }.getOrDefault(TravelMode.CAR)
                val pref = runCatching {
                    RoutePreference.valueOf(obj.optString("preference", RoutePreference.EASIEST.name))
                }.getOrDefault(RoutePreference.EASIEST)
                out.add(
                    SavedRouteRecord(
                        id = obj.optString("id", "route_${i}_${obj.optLong("savedAtMillis", 0L)}"),
                        title = obj.optString("title", "مسار محفوظ"),
                        startLat = obj.optDouble("startLat", 0.0),
                        startLng = obj.optDouble("startLng", 0.0),
                        targetLat = obj.optDouble("targetLat", 0.0),
                        targetLng = obj.optDouble("targetLng", 0.0),
                        travelMode = mode,
                        preference = pref,
                        totalDistanceMeters = obj.optDouble("totalDistanceMeters", 0.0),
                        estimatedDurationSeconds = obj.optInt("estimatedDurationSeconds", 60),
                        savedAtMillis = obj.optLong("savedAtMillis", System.currentTimeMillis()),
                        points = points,
                        instructions = instructions
                    )
                )
            }
            out.sortedByDescending { it.savedAtMillis }
        }.getOrDefault(emptyList())
    }

    @Synchronized
    fun saveRoute(
        context: Context,
        title: String,
        startLat: Double,
        startLng: Double,
        targetLat: Double,
        targetLng: Double,
        travelMode: TravelMode,
        preference: RoutePreference,
        route: NavigationRouteResult.Success
    ): SavedRouteRecord {
        val current = listSavedRoutes(context).toMutableList()
        val dedupId = "${title.trim()}_${"%.4f_%.4f".format(Locale.US, targetLat, targetLng)}_${travelMode.name}"
        current.removeAll { it.id == dedupId }
        val record = SavedRouteRecord(
            id = dedupId,
            title = title.ifBlank { "مسار محفوظ" },
            startLat = startLat,
            startLng = startLng,
            targetLat = targetLat,
            targetLng = targetLng,
            travelMode = travelMode,
            preference = preference,
            totalDistanceMeters = route.totalDistanceMeters,
            estimatedDurationSeconds = route.estimatedDurationSeconds,
            savedAtMillis = System.currentTimeMillis(),
            points = route.points,
            instructions = route.instructions
        )
        current.add(0, record)
        writeAll(context, current.take(40))
        return record
    }

    @Synchronized
    fun deleteSavedRoute(context: Context, id: String): List<SavedRouteRecord> {
        val updated = listSavedRoutes(context).filterNot { it.id == id }
        writeAll(context, updated)
        return updated
    }

    fun findMatchingSavedRoute(
        context: Context,
        targetLat: Double,
        targetLng: Double,
        travelMode: TravelMode? = null
    ): SavedRouteRecord? {
        return listSavedRoutes(context).firstOrNull { rec ->
            val distToTarget = HaversinePrecisionNavigator.distanceMeters(rec.targetLat, rec.targetLng, targetLat, targetLng)
            distToTarget < 120.0 && (travelMode == null || rec.travelMode == travelMode)
        }
    }

    private fun writeAll(context: Context, list: List<SavedRouteRecord>) {
        val arr = JSONArray()
        list.forEach { r ->
            val obj = JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("startLat", r.startLat)
                put("startLng", r.startLng)
                put("targetLat", r.targetLat)
                put("targetLng", r.targetLng)
                put("travelMode", r.travelMode.name)
                put("preference", r.preference.name)
                put("totalDistanceMeters", r.totalDistanceMeters)
                put("estimatedDurationSeconds", r.estimatedDurationSeconds)
                put("savedAtMillis", r.savedAtMillis)
                put("points", JSONArray().apply {
                    r.points.forEach { pt ->
                        put(JSONArray().put(pt.lat).put(pt.lon))
                    }
                })
                put("instructions", JSONArray().apply {
                    r.instructions.forEach { ins ->
                        put(JSONObject().apply {
                            put("text", ins.text)
                            put("maneuverType", ins.maneuverType.name)
                            put("distanceRemaining", ins.distanceRemaining)
                            put("segmentDistance", ins.segmentDistance)
                            put("streetName", ins.streetName)
                            put("maneuverLat", ins.maneuverLat)
                            put("maneuverLon", ins.maneuverLon)
                            put("shapeIndex", ins.shapeIndex)
                        })
                    }
                })
            }
            arr.put(obj)
        }
        runCatching { storageFile(context).writeText(arr.toString()) }
    }

    fun buildShareText(
        destinationTitle: String,
        startLat: Double,
        startLng: Double,
        targetLat: Double,
        targetLng: Double,
        distanceMeters: Double,
        durationSeconds: Int,
        travelMode: TravelMode,
        preference: RoutePreference,
        prominentLandmarks: List<String> = emptyList()
    ): String {
        val distText = HaversinePrecisionNavigator.formatDistanceArabic(distanceMeters)
        val etaText = HaversinePrecisionNavigator.formatDurationArabic(durationSeconds)
        val landmarksLine = if (prominentLandmarks.isNotEmpty()) {
            "\n🏛️ أبرز المعالم في الطريق: ${prominentLandmarks.take(5).joinToString(" ← ")}"
        } else ""
        val originPart = if (startLat != 0.0 && startLng != 0.0) {
            String.format(Locale.US, "&origin=%.6f,%.6f", startLat, startLng)
        } else ""
        val mapUrl = String.format(
            Locale.US,
            "https://www.google.com/maps/dir/?api=1%s&destination=%.6f,%.6f&travelmode=%s",
            originPart,
            targetLat,
            targetLng,
            when (travelMode) {
                TravelMode.WALK -> "walking"
                TravelMode.MOTORCYCLE -> "two-wheeler"
                TravelMode.CAR -> "driving"
            }
        )
        return "🧭 خط السير إلى: $destinationTitle\n" +
            "${travelMode.emoji} الوسيلة: ${travelMode.labelAr} • ${preference.emoji} المسار: ${preference.labelAr}\n" +
            "📏 المسافة: $distText • ⏱️ الوقت المتوقع: $etaText" +
            landmarksLine +
            "\n📍 الموقع: $mapUrl"
    }

    fun shareViaWhatsApp(context: Context, text: String) {
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b")
        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return
            }
        }
        Toast.makeText(context, "واتساب غير مثبت — اختر تطبيقاً للمشاركة", Toast.LENGTH_SHORT).show()
        shareViaSystemChooser(context, text)
    }

    fun shareViaTelegram(context: Context, text: String) {
        val packages = listOf("org.telegram.messenger", "org.telegram.plus", "org.thunderdog.challegram")
        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return
            }
        }
        Toast.makeText(context, "تليجرام غير مثبت — اختر تطبيقاً للمشاركة", Toast.LENGTH_SHORT).show()
        shareViaSystemChooser(context, text)
    }

    fun shareViaSystemChooser(context: Context, text: String, chooserTitle: String = "مشاركة خط السير") {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
