package com.serviseyem.utils

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import com.serviseyem.navigation.HaversinePrecisionNavigator
import com.serviseyem.navigation.RealValhallaNavigator
import java.io.File
import java.util.Locale

object OfflinePlacesDb {
    @Volatile
    private var db: SQLiteDatabase? = null

    fun file(context: Context) = File(context.filesDir, "places/places.db")

    fun isInstalled(context: Context): Boolean = file(context).let { it.exists() && it.length() > 100_000L }

    fun rowCount(context: Context): Long {
        val database = open(context) ?: return 0L
        return try {
            database.rawQuery("SELECT COUNT(*) FROM places", null).use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    @Synchronized
    private fun open(context: Context): SQLiteDatabase? {
        db?.let { if (it.isOpen) return it }
        val f = file(context)
        if (!f.exists()) return null
        return try {
            SQLiteDatabase.openDatabase(f.absolutePath, null, SQLiteDatabase.OPEN_READONLY).also { db = it }
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun close() {
        try {
            db?.close()
        } catch (_: Exception) {
        }
        db = null
    }

    private fun likeEsc(s: String) = s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun iconFor(kind: String, name: String = ""): String {
        val n = name
        return when {
            n.contains("بريد") -> "📮"
            n.contains("شرطة") || n.contains("مخفر") -> "🚔"
            n.contains("صالة") || n.contains("قاعة") -> "🎊"
            n.contains("جامعة") || n.contains("كلية") || n.contains("مدرسة") -> "🎓"
            n.contains("مسجد") || (n.contains("جامع") && !n.contains("جامعة")) -> "🕌"
            n.contains("جولة") || n.contains("دوار") -> "🔄"
            n.contains("سوق") -> "🛍️"
            n.contains("مستشفى") || n.contains("مستوصف") -> "🏥"
            kind == "city" -> "🏙️"
            kind == "town" -> "🏘️"
            kind == "village" || kind == "hamlet" -> "🏡"
            kind == "road" -> "🛣️"
            kind == "poi" -> "📌"
            else -> "📍"
        }
    }

    private fun arabicKind(kind: String) = when (kind) {
        "city" -> "مدينة"
        "town" -> "بلدة"
        "village" -> "قرية"
        "hamlet" -> "قرية صغيرة"
        "suburb" -> "ضاحية"
        "neighbourhood" -> "حي"
        "road" -> "شارع"
        "poi" -> "معلم"
        else -> "مكان"
    }

    private data class Row(
        val name: String,
        val norm: String,
        val kind: String,
        val imp: Int,
        val lat: Double,
        val lng: Double
    )

    fun search(
        context: Context,
        query: String,
        userLat: Double,
        userLng: Double,
        limit: Int = 25
    ): List<RealValhallaNavigator.SearchAddressResult> {
        val database = open(context) ?: return emptyList()
        val normQuery = ArabicNormalizer.normalize(query)
        val variants = DialectSynonyms.expand(query)
            .ifEmpty { listOf(normQuery) }
            .filter { it.length >= 2 }
            .take(8)
        val rows = LinkedHashMap<String, Pair<Row, Int>>()

        fun addRows(sql: String, args: Array<String>, matchTerm: String) {
            try {
                database.rawQuery(sql, args).use { c ->
                    while (c.moveToNext()) {
                        val r = Row(c.getString(0), c.getString(1), c.getString(2), c.getInt(3), c.getDouble(4), c.getDouble(5))
                        val q = if (r.norm == matchTerm) 3 else if (r.norm.startsWith(matchTerm)) 2 else 1
                        val k = "${r.norm}_${"%.3f".format(Locale.US, r.lat)}_${"%.3f".format(Locale.US, r.lng)}"
                        val prev = rows[k]
                        if (prev == null || prev.second < q) rows[k] = r to q
                    }
                }
            } catch (_: Exception) {
            }
        }

        // 1) Multi-token AND query if user typed multiple words (e.g. "جولة المصباحي" or "صرافة حدة")
        val tokens = normQuery.split(' ').filter { it.length >= 2 }
        if (tokens.size >= 2) {
            val whereClause = tokens.joinToString(" AND ") { "name_norm LIKE ? ESCAPE '\\'" }
            val args = tokens.map { "%${likeEsc(it)}%" }.toTypedArray()
            addRows(
                "SELECT name, name_norm, kind, importance, lat, lng FROM places WHERE $whereClause ORDER BY importance DESC LIMIT 60",
                args,
                normQuery
            )
        }

        // 2) Full & expanded dialect variant queries
        for (v in variants) {
            val esc = likeEsc(v)
            addRows(
                "SELECT name, name_norm, kind, importance, lat, lng FROM places WHERE name_norm LIKE ? ESCAPE '\\' ORDER BY importance DESC LIMIT 60",
                arrayOf("%$esc%"),
                v
            )
        }

        // 3) Typo-tolerant fallback via bounded 2-char prefix scan when strict LIKE returns too few rows
        if (rows.size < 8 && normQuery.length >= 3) {
            val looseTokens = ArabicNormalizer.normalizeLoose(query)
                .split(' ')
                .filter { it.length >= 3 }
                .take(2)
            for (tk in looseTokens) {
                val p2 = likeEsc(tk.take(2))
                for (prefixArg in listOf("%$p2%", "%ال$p2%")) {
                    try {
                        database.rawQuery(
                            "SELECT name, name_norm, kind, importance, lat, lng FROM places WHERE name_norm LIKE ? ESCAPE '\\' ORDER BY importance DESC LIMIT 220",
                            arrayOf(prefixArg)
                        ).use { c ->
                            while (c.moveToNext()) {
                                val r = Row(c.getString(0), c.getString(1), c.getString(2), c.getInt(3), c.getDouble(4), c.getDouble(5))
                                val fScore = CrossFuzzySearchEngine.fuzzyTokenMatchScore(query, r.name)
                                if (fScore >= 64) {
                                    val k = "${r.norm}_${"%.3f".format(Locale.US, r.lat)}_${"%.3f".format(Locale.US, r.lng)}"
                                    val rankQ = if (fScore >= 82) 2 else 1
                                    val prev = rows[k]
                                    if (prev == null || prev.second < rankQ) rows[k] = r to rankQ
                                }
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }

        val hasUser = LandmarkAddress.isValid(userLat, userLng)
        return rows.values.sortedWith(
            compareByDescending<Pair<Row, Int>> { it.second }
                .thenByDescending { it.first.imp }
                .thenBy {
                    if (hasUser) HaversinePrecisionNavigator.calculateDistance(userLat, userLng, it.first.lat, it.first.lng)
                    else 0.0
                }
        ).take(limit).map { (r, _) ->
            RealValhallaNavigator.SearchAddressResult(
                displayName = "${r.name} — ${arabicKind(r.kind)}",
                shortName = r.name,
                latitude = r.lat,
                longitude = r.lng,
                category = "offline",
                icon = iconFor(r.kind, r.name)
            )
        }
    }

    /** أقرب مكان مسمّى ضمن maxMeters (لتسمية النقطة المختارة من الخريطة). */
    fun nearest(context: Context, lat: Double, lng: Double, maxMeters: Double = 400.0): String? {
        val database = open(context) ?: return null
        val dLat = maxMeters / 111_195.0
        val dLng = dLat / kotlin.math.cos(Math.toRadians(lat)).coerceAtLeast(0.2)
        return try {
            database.rawQuery(
                "SELECT name, lat, lng FROM places WHERE lat BETWEEN ? AND ? AND lng BETWEEN ? AND ? LIMIT 60",
                arrayOf((lat - dLat).toString(), (lat + dLat).toString(), (lng - dLng).toString(), (lng + dLng).toString())
            ).use { c ->
                var best: String? = null
                var bestD = maxMeters
                while (c.moveToNext()) {
                    val d = HaversinePrecisionNavigator.calculateDistance(lat, lng, c.getDouble(1), c.getDouble(2))
                    if (d < bestD) {
                        bestD = d
                        best = c.getString(0)
                    }
                }
                best
            }
        } catch (_: Exception) {
            null
        }
    }

    fun listMajor(context: Context, limit: Int = 150): List<RealValhallaNavigator.SearchAddressResult> {
        val database = open(context) ?: return emptyList()
        return try {
            database.rawQuery(
                "SELECT name, kind, lat, lng FROM places WHERE kind IN ('city','town','suburb','neighbourhood') ORDER BY importance DESC LIMIT ?",
                arrayOf(limit.toString())
            ).use { c ->
                val out = mutableListOf<RealValhallaNavigator.SearchAddressResult>()
                while (c.moveToNext()) {
                    out.add(
                        RealValhallaNavigator.SearchAddressResult(
                            displayName = c.getString(0),
                            shortName = c.getString(0),
                            latitude = c.getDouble(2),
                            longitude = c.getDouble(3),
                            category = "offline",
                            icon = iconFor(c.getString(1))
                        )
                    )
                }
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    data class SpatialPlace(
        val name: String,
        val kind: String,
        val importance: Int,
        val lat: Double,
        val lng: Double
    )

    fun queryInBounds(
        context: Context,
        minLat: Double,
        maxLat: Double,
        minLng: Double,
        maxLng: Double,
        limit: Int = 160
    ): List<SpatialPlace> {
        val database = open(context) ?: return emptyList()
        return try {
            database.rawQuery(
                "SELECT name, kind, importance, lat, lng FROM places WHERE lat BETWEEN ? AND ? AND lng BETWEEN ? AND ? ORDER BY importance DESC LIMIT ?",
                arrayOf(
                    minLat.toString(),
                    maxLat.toString(),
                    minLng.toString(),
                    maxLng.toString(),
                    limit.toString()
                )
            ).use { c ->
                val out = mutableListOf<SpatialPlace>()
                while (c.moveToNext()) {
                    out.add(
                        SpatialPlace(
                            name = c.getString(0),
                            kind = c.getString(1),
                            importance = c.getInt(2),
                            lat = c.getDouble(3),
                            lng = c.getDouble(4)
                        )
                    )
                }
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
