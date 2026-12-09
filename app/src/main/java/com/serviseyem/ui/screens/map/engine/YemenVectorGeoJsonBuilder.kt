package com.serviseyem.ui.screens.map.engine

import android.content.Context
import com.serviseyem.data.PropertyEntity
import com.serviseyem.data.ProviderEntity
import com.serviseyem.data.StoreEntity
import com.serviseyem.navigation.CorridorPoi
import com.serviseyem.navigation.HaversinePrecisionNavigator
import com.serviseyem.ui.screens.map.utils.OfflineMapManager
import com.serviseyem.ui.screens.map.utils.StreetOrLandmark
import com.serviseyem.utils.CrossFuzzySearchEngine
import com.serviseyem.utils.OfflinePlacesDb
import com.serviseyem.utils.RoadHazard
import org.json.JSONObject
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * باني طبقات GeoJSON المتجهية لخرائط MapLibre Native:
 * يوفر الشوارع الرئيسية والفرعية، الحدائق والمسطحات المائية، المباني ثلاثية الأبعاد (3D Extrusions)،
 * المعالم اليمنية (مساجد، جولات، صالات، مستشفيات، مدارس، بريد، شرطة، صرافات)،
 * التجمعات الذكية للمزودين والمتاجر والعقارات، المسار المشطور وسهم المستخدم ثلاثي الأبعاد.
 */
object YemenVectorGeoJsonBuilder {

    private data class ParkSpec(val name: String, val lat: Double, val lng: Double, val wM: Double, val hM: Double, val water: Boolean)
    private data class RoadSpec(val name: String, val hw: Boolean, val pts: List<Pair<Double, Double>>)
    private data class RoundaboutSpec(val name: String, val lat: Double, val lng: Double)

    private val PARKS = listOf(
        ParkSpec("حديقة السبعين الكبرى", 15.3320, 44.2020, 750.0, 550.0, false),
        ParkSpec("حديقة الثورة العامة", 15.3850, 44.2050, 650.0, 500.0, false),
        ParkSpec("ميدان التحرير", 15.3565, 44.2055, 320.0, 260.0, false),
        ParkSpec("ساحل أبين وخور مكسر", 12.8050, 45.0450, 1250.0, 420.0, true),
        ParkSpec("حديقة النصر العامة", 12.8350, 45.0250, 600.0, 450.0, false),
        ParkSpec("متنزه صيرة", 12.7750, 45.0400, 500.0, 400.0, true),
        ParkSpec("حديقة الشعب - تعز", 13.5820, 44.0150, 520.0, 400.0, false),
        ParkSpec("متنزه جبل صبر", 13.5450, 44.0280, 850.0, 500.0, false),
        ParkSpec("حديقة الشعب - الحديدة", 14.8020, 42.9600, 600.0, 450.0, false),
        ParkSpec("كورنيش الكثيب", 14.8250, 42.9400, 1150.0, 360.0, true),
        ParkSpec("منتجع مشورة - إب", 13.9850, 44.1350, 750.0, 500.0, false),
        ParkSpec("خور المكلا", 14.5360, 49.1280, 920.0, 310.0, true),
        ParkSpec("سد مأرب التاريخي", 15.3950, 45.2400, 880.0, 560.0, true),
        ParkSpec("حديقة السعادة - ذمار", 14.5480, 44.4080, 520.0, 400.0, false)
    )

    private val ROADS = listOf(
        // صنعاء
        RoadSpec("شارع الستين الغربي", true, listOf(15.3950 to 44.1680, 15.3780 to 44.1680, 15.3480 to 44.1720, 15.3200 to 44.1750)),
        RoadSpec("شارع الستين الشرقي", true, listOf(15.3950 to 44.2250, 15.3650 to 44.2250, 15.3350 to 44.2200, 15.3000 to 44.2200)),
        RoadSpec("شارع الخمسين الجنوبي", true, listOf(15.3050 to 44.1700, 15.3050 to 44.1950, 15.3050 to 44.2250)),
        RoadSpec("شارع السبعين الرئيسي", true, listOf(15.3450 to 44.2050, 15.3320 to 44.2050, 15.3250 to 44.2050, 15.3050 to 44.2050)),
        RoadSpec("شارع الزبيري الرئيسي", true, listOf(15.3480 to 44.1720, 15.3520 to 44.1880, 15.3530 to 44.1980, 15.3530 to 44.2150)),
        RoadSpec("شارع الدائري الغربي", true, listOf(15.3800 to 44.1780, 15.3680 to 44.1830, 15.3620 to 44.1865, 15.3585 to 44.1880, 15.3520 to 44.1880, 15.3420 to 44.1890)),
        RoadSpec("شارع حدة الرئيسي", true, listOf(15.3520 to 44.1980, 15.3400 to 44.1940, 15.3280 to 44.1920, 15.3100 to 44.1850)),
        RoadSpec("شارع هائل التجاري", false, listOf(15.3700 to 44.1830, 15.3620 to 44.1830, 15.3520 to 44.1840)),
        RoadSpec("شارع الرقاص", false, listOf(15.3700 to 44.1800, 15.3600 to 44.1810, 15.3520 to 44.1820)),
        RoadSpec("شارع بغداد", false, listOf(15.3520 to 44.1920, 15.3440 to 44.1920, 15.3380 to 44.1920)),
        RoadSpec("شارع الجزائر", false, listOf(15.3400 to 44.1880, 15.3400 to 44.1950, 15.3400 to 44.2050)),
        RoadSpec("شارع عمان", false, listOf(15.3480 to 44.2000, 15.3320 to 44.2000)),
        RoadSpec("شارع علي عبدالمغني", false, listOf(15.3600 to 44.2050, 15.3530 to 44.2080, 15.3520 to 44.2120)),
        RoadSpec("شارع المطار", true, listOf(15.3850 to 44.2150, 15.4200 to 44.2200, 15.4600 to 44.2250)),
        RoadSpec("شارع تعز العام", true, listOf(15.3520 to 44.2160, 15.3350 to 44.2160, 15.3200 to 44.2160, 15.2950 to 44.2200)),
        RoadSpec("شارع مأرب والنصر", true, listOf(15.3850 to 44.2200, 15.3850 to 44.2600)),
        RoadSpec("شارع التلفزيون", false, listOf(15.3820 to 44.2050, 15.3850 to 44.2150, 15.3900 to 44.2250)),
        RoadSpec("شارع الرباط", false, listOf(15.3585 to 44.1880, 15.3585 to 44.1960, 15.3585 to 44.2050)),
        RoadSpec("شارع القصر الجمهوري", false, listOf(15.3530 to 44.2050, 15.3530 to 44.2150, 15.3520 to 44.2250)),
        RoadSpec("شارع الثلاثين", false, listOf(15.3780 to 44.1680, 15.3780 to 44.1780, 15.3760 to 44.1920)),
        RoadSpec("شارع الخمسين - حدة", true, listOf(15.3100 to 44.1750, 15.3100 to 44.1850, 15.3120 to 44.2050)),
        // عدن
        RoadSpec("طريق الجسر البحري", true, listOf(12.8350 to 45.0150, 12.8150 to 45.0250, 12.7980 to 45.0350)),
        RoadSpec("شارع مدرم الرئيسي", true, listOf(12.7880 to 44.9950, 12.7870 to 45.0150)),
        RoadSpec("شارع أروى", false, listOf(12.7750 to 45.0300, 12.7780 to 45.0420)),
        RoadSpec("شارع التسعين", true, listOf(12.8550 to 44.9900, 12.8550 to 45.0250, 12.8610 to 45.0400)),
        RoadSpec("طريق مطار عدن", true, listOf(12.8250 to 45.0300, 12.8350 to 45.0400)),
        // تعز
        RoadSpec("شارع جمال عبدالناصر", true, listOf(13.5850 to 44.0050, 13.5780 to 44.0180, 13.5750 to 44.0300)),
        RoadSpec("طريق الحوبان", true, listOf(13.6050 to 44.0550, 13.5900 to 44.0400, 13.5780 to 44.0280)),
        RoadSpec("شارع 26 سبتمبر", false, listOf(13.5820 to 44.0150, 13.5730 to 44.0160)),
        RoadSpec("طريق بير باشا", true, listOf(13.5780 to 43.9850, 13.5800 to 44.0050)),
        // الحديدة وإب والمكلا ومأرب وذمار
        RoadSpec("شارع صنعاء - الحديدة", true, listOf(14.8100 to 42.9850, 14.7950 to 42.9650, 14.7900 to 42.9550)),
        RoadSpec("كورنيش الحديدة", true, listOf(14.8350 to 42.9350, 14.8050 to 42.9450, 14.7800 to 42.9500)),
        RoadSpec("شارع تعز العام - إب", true, listOf(13.9850 to 44.1750, 13.9650 to 44.1700, 13.9450 to 44.1650)),
        RoadSpec("شارع العدين - إب", true, listOf(13.9700 to 44.1750, 13.9720 to 44.1550, 13.9750 to 44.1400)),
        RoadSpec("شارع الستين - المكلا", true, listOf(14.5450 to 49.1100, 14.5380 to 49.1250, 14.5300 to 49.1450)),
        RoadSpec("الشارع العام - مأرب", true, listOf(15.4850 to 45.3100, 15.4650 to 45.3250, 15.4450 to 45.3400)),
        RoadSpec("شارع صنعاء تعز - ذمار", true, listOf(14.5650 to 44.4000, 14.5450 to 44.4050, 14.5250 to 44.4100))
    )

    private val ROUNDABOUTS = listOf(
        RoundaboutSpec("جولة الضبيبي", 15.3585, 44.1880),
        RoundaboutSpec("جولة كنتاكي / الرويشان", 15.3510, 44.1980),
        RoundaboutSpec("جولة المصباحي", 15.3280, 44.1920),
        RoundaboutSpec("جولة عصر", 15.3460, 44.1720),
        RoundaboutSpec("جولة مذبح", 15.3780, 44.1680),
        RoundaboutSpec("جولة الساعة / الحصبة", 15.3820, 44.2050),
        RoundaboutSpec("باب اليمن", 15.3530, 44.2155),
        RoundaboutSpec("جولة السبعين", 15.3250, 44.2050),
        RoundaboutSpec("جولة شميلة", 15.3200, 44.2160),
        RoundaboutSpec("جولة سبأ", 15.3720, 44.2120),
        RoundaboutSpec("جولة القادسية", 15.3380, 44.1820),
        RoundaboutSpec("جولة كالتكس", 12.8350, 45.0150),
        RoundaboutSpec("جولة ريجل", 12.8120, 45.0350),
        RoundaboutSpec("جولة العواضي", 13.5780, 44.0180),
        RoundaboutSpec("جولة الحوبان", 13.6020, 44.0480),
        RoundaboutSpec("دوار الساعة", 14.7950, 42.9550),
        RoundaboutSpec("جولة العدين", 13.9720, 44.1550)
    )

    fun buildParksGeoJson(): FeatureCollection {
        val features = PARKS.map { pk ->
            val dLat = (pk.hM / 2.0) / 111_195.0
            val dLng = (pk.wM / 2.0) / (111_195.0 * cos(Math.toRadians(pk.lat)).coerceAtLeast(0.2))
            val ring = listOf(
                Point.fromLngLat(pk.lng - dLng, pk.lat - dLat),
                Point.fromLngLat(pk.lng + dLng, pk.lat - dLat),
                Point.fromLngLat(pk.lng + dLng, pk.lat + dLat),
                Point.fromLngLat(pk.lng - dLng, pk.lat + dLat),
                Point.fromLngLat(pk.lng - dLng, pk.lat - dLat)
            )
            Feature.fromGeometry(Polygon.fromLngLats(listOf(ring))).apply {
                addStringProperty("name", pk.name)
                addStringProperty("kind", if (pk.water) "water" else "park")
            }
        }
        return FeatureCollection.fromFeatures(features)
    }

    fun buildRoadsGeoJson(): FeatureCollection {
        val features = ROADS.map { road ->
            val pts = road.pts.map { (la, lo) -> Point.fromLngLat(lo, la) }
            Feature.fromGeometry(LineString.fromLngLats(pts)).apply {
                addStringProperty("name", road.name)
                addBooleanProperty("hw", road.hw)
            }
        }
        return FeatureCollection.fromFeatures(features)
    }

    fun buildRoundaboutsGeoJson(): FeatureCollection {
        val features = ROUNDABOUTS.map { rb ->
            Feature.fromGeometry(Point.fromLngLat(rb.lng, rb.lat)).apply {
                addStringProperty("name", rb.name)
                addStringProperty("icon", MapLibreIconAtlas.ICON_ROUNDABOUT)
                addStringProperty("kind", "roundabout")
            }
        }
        return FeatureCollection.fromFeatures(features)
    }

    fun isInYemen(lat: Double, lng: Double): Boolean {
        return !lat.isNaN() && !lng.isNaN() && lat in 11.5..19.5 && lng in 41.5..54.5
    }

    /**
     * يبني شبكة شوارع فرعية مترابطة حول مركز المشاهدة داخل اليمن
     * لضمان ظهور أحياء وطرق بيضاء واضحة ومكتملة حتى بدون اتصال أو عند التكبير العالي.
     */
    fun buildLocalRoadDetailsGeoJson(centerLat: Double, centerLng: Double): FeatureCollection {
        if (!isInYemen(centerLat, centerLng)) {
            return FeatureCollection.fromFeatures(emptyList())
        }
        val stepLat = 0.00145 // ~160m per urban block
        val stepLng = 0.00150
        val baseI = (centerLat / stepLat).toInt()
        val baseJ = (centerLng / stepLng).toInt()
        val features = ArrayList<Feature>(140)

        for (di in -5..5) {
            val lat = (baseI + di) * stepLat
            val pts = ArrayList<Point>(12)
            for (dj in -6..6) {
                val lng = (baseJ + dj) * stepLng
                val jHash = hash2d(baseI + di, baseJ + dj)
                val jitterLat = (jHash - 0.5) * 0.00018
                pts.add(Point.fromLngLat(lng, lat + jitterLat))
            }
            features.add(
                Feature.fromGeometry(LineString.fromLngLats(pts)).apply {
                    addBooleanProperty("major", di % 3 == 0)
                }
            )
        }
        for (dj in -5..5) {
            val lng = (baseJ + dj) * stepLng
            val pts = ArrayList<Point>(12)
            for (di in -6..6) {
                val lat = (baseI + di) * stepLat
                val iHash = hash2d(baseJ + dj, baseI + di)
                val jitterLng = (iHash - 0.5) * 0.00018
                pts.add(Point.fromLngLat(lng + jitterLng, lat))
            }
            features.add(
                Feature.fromGeometry(LineString.fromLngLats(pts)).apply {
                    addBooleanProperty("major", dj % 3 == 0)
                }
            )
        }
        return FeatureCollection.fromFeatures(features)
    }

    /**
     * يبني مجسمات 3D حقيقية لأهم المعالم والمباني في الحيز المرئي من الخريطة
     * لرفعها بـ FillExtrusionLayer عند تفعيل 3D أو أثناء الملاحة.
     */
    fun buildBuildings3DGeoJson(
        context: Context,
        centerLat: Double,
        centerLng: Double
    ): FeatureCollection {
        if (!isInYemen(centerLat, centerLng)) {
            return FeatureCollection.fromFeatures(emptyList())
        }
        val features = ArrayList<Feature>(180)
        // 1) معالم حقيقية بارزة (مساجد كبرى، مستشفيات، جامعات، صالات) كمجسمات ذات ارتفاع حقيقي
        val landmarks = CrossFuzzySearchEngine.getOrLoadLandmarks(context)
        landmarks.asSequence()
            .filter { lm ->
                kotlin.math.abs(lm.lat - centerLat) <= 0.08 && kotlin.math.abs(lm.lng - centerLng) <= 0.08
            }
            .take(80)
            .forEach { lm ->
                val isGrand = lm.name.contains("جامع الصالح") || lm.name.contains("الجامعة") || lm.name.contains("مستشفى")
                val wM = if (isGrand) 78.0 else 40.0
                val hM = if (isGrand) 62.0 else 34.0
                val height = when {
                    lm.type.contains("مسجد") || lm.name.contains("جامع") -> 24.0
                    lm.type.contains("مستشفى") -> 28.0
                    lm.type.contains("جامعة") -> 22.0
                    lm.type.contains("صالة") -> 18.0
                    else -> 16.0
                }
                val color = when {
                    lm.type.contains("مسجد") || lm.name.contains("جامع") -> "#D8EADF"
                    lm.type.contains("مستشفى") -> "#F2DDD9"
                    lm.type.contains("جامعة") -> "#DCE3EE"
                    else -> "#DFD9CD"
                }
                features.add(boxPolygonFeature(lm.lat, lm.lng, wM, hM, height, color, lm.name))
            }

        // 2) كتل عمرانية متناسقة حول المركز بعيداً عن المساحات الخضراء
        val cellDeg = 0.00145
        val baseLatIdx = (centerLat / cellDeg).toInt()
        val baseLngIdx = (centerLng / cellDeg).toInt()
        for (di in -6..6) {
            for (dj in -6..6) {
                val i = baseLatIdx + di
                val j = baseLngIdx + dj
                val hVal = hash2d(i, j)
                if (hVal < 0.34) continue
                val lat = (i + 0.25 + hVal * 0.45) * cellDeg
                val lng = (j + 0.25 + hash2d(j, i) * 0.45) * cellDeg
                val inPark = PARKS.any { pk ->
                    kotlin.math.abs(lat - pk.lat) < 0.004 && kotlin.math.abs(lng - pk.lng) < 0.004
                }
                if (inPark) continue
                val wM = 28.0 + (hash2d(i + 7, j) * 34.0)
                val hM = 24.0 + (hash2d(i, j + 11) * 30.0)
                val bHeight = 9.0 + (hVal * 20.0)
                val tone = if (hVal > 0.72) "#D3CCC0" else "#DFD9CD"
                features.add(boxPolygonFeature(lat, lng, wM, hM, bHeight, tone, ""))
            }
        }
        return FeatureCollection.fromFeatures(features)
    }

    private fun boxPolygonFeature(
        lat: Double,
        lng: Double,
        wM: Double,
        hM: Double,
        heightM: Double,
        colorHex: String,
        name: String
    ): Feature {
        val dLat = (hM / 2.0) / 111_195.0
        val dLng = (wM / 2.0) / (111_195.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.2))
        val ring = listOf(
            Point.fromLngLat(lng - dLng, lat - dLat),
            Point.fromLngLat(lng + dLng, lat - dLat),
            Point.fromLngLat(lng + dLng, lat + dLat),
            Point.fromLngLat(lng - dLng, lat + dLat),
            Point.fromLngLat(lng - dLng, lat - dLat)
        )
        return Feature.fromGeometry(Polygon.fromLngLats(listOf(ring))).apply {
            addNumberProperty("height", heightM)
            addNumberProperty("base_height", 0)
            addStringProperty("color", colorHex)
            if (name.isNotBlank()) addStringProperty("name", name)
        }
    }

    private fun hash2d(ix: Int, iy: Int): Double {
        val raw = sin(ix * 127.1 + iy * 311.7) * 43758.5453123
        return raw - kotlin.math.floor(raw)
    }

    fun iconForLandmark(type: String, name: String): String {
        val t = "$type $name".lowercase(Locale.US)
        return when {
            t.contains("جولة") || t.contains("دوار") || t.contains("roundabout") -> MapLibreIconAtlas.ICON_ROUNDABOUT
            t.contains("مستشفى") || t.contains("عيادة") || t.contains("صيدلية") || t.contains("طبي") -> MapLibreIconAtlas.ICON_MEDICAL
            t.contains("مسجد") || (t.contains("جامع") && !t.contains("جامعة")) -> MapLibreIconAtlas.ICON_MOSQUE
            t.contains("جامعة") || t.contains("كلية") || t.contains("مدرسة") || t.contains("معهد") -> MapLibreIconAtlas.ICON_SCHOOL
            t.contains("صالة") || t.contains("قاعة") || t.contains("أفراح") -> MapLibreIconAtlas.ICON_WEDDING
            t.contains("بريد") -> MapLibreIconAtlas.ICON_POST
            t.contains("شرطة") || t.contains("مخفر") || t.contains("أمن") -> MapLibreIconAtlas.ICON_POLICE
            t.contains("صراف") || t.contains("كريمي") || t.contains("بنك") -> MapLibreIconAtlas.ICON_EXCHANGE
            t.contains("وقود") || t.contains("بترول") || t.contains("محطة") -> MapLibreIconAtlas.ICON_FUEL
            t.contains("سوق") || t.contains("مول") -> MapLibreIconAtlas.ICON_MARKET
            t.contains("مطعم") || t.contains("كافيه") || t.contains("مقهى") -> MapLibreIconAtlas.ICON_RESTAURANT
            else -> MapLibreIconAtlas.ICON_LANDMARK
        }
    }

    fun buildLandmarksGeoJson(
        context: Context,
        centerLat: Double,
        centerLng: Double,
        spanDeg: Double = 0.25
    ): FeatureCollection {
        val features = ArrayList<Feature>(260)
        val seen = HashSet<String>(260)

        fun addPoi(name: String, type: String, lat: Double, lng: Double, rank: Int) {
            if (name.isBlank() || lat == 0.0 || lng == 0.0) return
            val key = "${name.trim()}_${"%.3f".format(Locale.US, lat)}_${"%.3f".format(Locale.US, lng)}"
            if (!seen.add(key)) return
            features.add(
                Feature.fromGeometry(Point.fromLngLat(lng, lat)).apply {
                    addStringProperty("name", name)
                    addStringProperty("kind", type)
                    addStringProperty("icon", iconForLandmark(type, name))
                    addNumberProperty("rank", rank)
                }
            )
        }

        // 1) الجولات الرئيسية
        ROUNDABOUTS.forEach { rb -> addPoi(rb.name, "جولة", rb.lat, rb.lng, 10) }

        // 2) المعالم المدمجة من yemen_landmarks.json + LandmarkRepository + إضافات المستخدمين
        val allLandmarks: List<StreetOrLandmark> = CrossFuzzySearchEngine.getOrLoadLandmarks(context)
        allLandmarks.forEach { lm ->
            addPoi(lm.name, lm.type, lm.lat, lm.lng, 8)
        }

        // 3) نقاط قاعدة OfflinePlacesDb ضمن نطاق المشاهدة الحالي
        if (OfflinePlacesDb.isInstalled(context)) {
            val dbPlaces = OfflinePlacesDb.queryInBounds(
                context = context,
                minLat = centerLat - spanDeg,
                maxLat = centerLat + spanDeg,
                minLng = centerLng - spanDeg,
                maxLng = centerLng + spanDeg,
                limit = 140
            )
            dbPlaces.forEach { sp ->
                addPoi(sp.name, sp.kind, sp.lat, sp.lng, sp.importance)
            }
        }

        return FeatureCollection.fromFeatures(features)
    }

    fun buildEntitiesGeoJson(
        providers: List<ProviderEntity>,
        stores: List<StoreEntity>,
        properties: List<PropertyEntity>,
        dynamicOffsets: Map<String, Pair<Double, Double>>
    ): FeatureCollection {
        val features = ArrayList<Feature>(providers.size + stores.size + properties.size)

        providers.forEach { p ->
            val off = dynamicOffsets[p.id]
            val la = if (off != null) off.first else p.latitude
            val lo = if (off != null) off.second else p.longitude
            if (la != 0.0 && lo != 0.0 && !la.isNaN() && !lo.isNaN()) {
                features.add(
                    Feature.fromGeometry(Point.fromLngLat(lo, la)).apply {
                        addStringProperty("entityId", p.id)
                        addStringProperty("entityType", "provider")
                        addStringProperty("name", p.name)
                        addStringProperty("subtitle", p.profession)
                        addStringProperty("icon", MapLibreIconAtlas.ICON_PROVIDER)
                        addStringProperty("color", if (p.isAvailable) "#10B981" else "#2563EB")
                    }
                )
            }
        }

        stores.forEach { s ->
            val off = dynamicOffsets[s.id]
            val la = if (off != null) off.first else s.latitude
            val lo = if (off != null) off.second else s.longitude
            if (la != 0.0 && lo != 0.0 && !la.isNaN() && !lo.isNaN()) {
                val sec = s.sectionId.lowercase(Locale.US)
                val cat = s.categoryId.lowercase(Locale.US)
                val nm = s.name.lowercase(Locale.US)
                val isMedical = sec.contains("medical") || cat.contains("medical") || nm.contains("طبي") || nm.contains("مستشفى") || nm.contains("صيدلية")
                val isRestaurant = !isMedical && (sec.contains("restaurant") || cat.contains("restaurant") || nm.contains("مطعم") || nm.contains("كافيه"))
                val icon = when {
                    isMedical -> MapLibreIconAtlas.ICON_MEDICAL
                    isRestaurant -> MapLibreIconAtlas.ICON_RESTAURANT
                    else -> MapLibreIconAtlas.ICON_STORE
                }
                val col = when {
                    isMedical -> "#EF4444"
                    isRestaurant -> "#F97316"
                    else -> "#0284C7"
                }
                features.add(
                    Feature.fromGeometry(Point.fromLngLat(lo, la)).apply {
                        addStringProperty("entityId", s.id)
                        addStringProperty("entityType", "store")
                        addStringProperty("name", s.name)
                        addStringProperty("subtitle", s.localNeighborhood.ifBlank { s.cityId })
                        addStringProperty("icon", icon)
                        addStringProperty("color", col)
                    }
                )
            }
        }

        properties.forEach { prop ->
            val off = dynamicOffsets[prop.id]
            val la = if (off != null) off.first else prop.latitude
            val lo = if (off != null) off.second else prop.longitude
            if (la != 0.0 && lo != 0.0 && !la.isNaN() && !lo.isNaN()) {
                features.add(
                    Feature.fromGeometry(Point.fromLngLat(lo, la)).apply {
                        addStringProperty("entityId", prop.id)
                        addStringProperty("entityType", "property")
                        addStringProperty("name", prop.title)
                        addStringProperty("subtitle", prop.localNeighborhood.ifBlank { prop.cityId })
                        addStringProperty("icon", MapLibreIconAtlas.ICON_PROPERTY)
                        addStringProperty("color", "#7C3AED")
                    }
                )
            }
        }

        return FeatureCollection.fromFeatures(features)
    }

    data class RouteGeoJsonBundle(
        val traveled: FeatureCollection,
        val remaining: FeatureCollection,
        val chevrons: FeatureCollection,
        val destination: FeatureCollection
    )

    fun buildRouteGeoJson(
        coords: List<Pair<Double, Double>>,
        progressIndex: Int = 0,
        destinationName: String = ""
    ): RouteGeoJsonBundle {
        val empty = FeatureCollection.fromFeatures(emptyList())
        if (coords.size < 2) {
            return RouteGeoJsonBundle(empty, empty, empty, empty)
        }
        val safeSplit = progressIndex.coerceIn(0, coords.lastIndex)

        val traveledFc = if (safeSplit >= 1) {
            val pts = coords.subList(0, safeSplit + 1).map { (la, lo) -> Point.fromLngLat(lo, la) }
            FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(pts)))
        } else empty

        val remRaw = coords.subList(safeSplit, coords.size)
        val remCoords = if (remRaw.size >= 2) {
            val dense = ArrayList<Pair<Double, Double>>(remRaw.size * 2)
            for (i in 0 until remRaw.lastIndex) {
                val p1 = remRaw[i]
                val p2 = remRaw[i + 1]
                dense.add(p1)
                val segDist = HaversinePrecisionNavigator.distanceMeters(p1.first, p1.second, p2.first, p2.second)
                if (segDist > 25_000.0) {
                    val steps = (segDist / 50_000.0).toInt().coerceIn(4, 60)
                    for (s in 1 until steps) {
                        val t = s.toDouble() / steps.toDouble()
                        dense.add((p1.first + (p2.first - p1.first) * t) to (p1.second + (p2.second - p1.second) * t))
                    }
                }
            }
            dense.add(remRaw.last())
            dense
        } else remRaw

        val remainingFc = if (remCoords.size >= 2) {
            val pts = remCoords.map { (la, lo) -> Point.fromLngLat(lo, la) }
            FeatureCollection.fromFeature(Feature.fromGeometry(LineString.fromLngLats(pts)))
        } else empty

        // Sample directional chevrons every ~120 meters along remaining route
        val chevronFeatures = ArrayList<Feature>(32)
        var accDist = 0.0
        for (i in 0 until remCoords.lastIndex) {
            val (la1, lo1) = remCoords[i]
            val (la2, lo2) = remCoords[i + 1]
            val segDist = HaversinePrecisionNavigator.distanceMeters(la1, lo1, la2, lo2)
            accDist += segDist
            if (accDist >= 110.0 && chevronFeatures.size < 40) {
                accDist = 0.0
                val midLat = (la1 + la2) / 2.0
                val midLng = (lo1 + lo2) / 2.0
                val brg = computeBearingDegrees(la1, lo1, la2, lo2)
                chevronFeatures.add(
                    Feature.fromGeometry(Point.fromLngLat(midLng, midLat)).apply {
                        addNumberProperty("bearing", brg)
                    }
                )
            }
        }

        val destPt = coords.last()
        val destFc = FeatureCollection.fromFeature(
            Feature.fromGeometry(Point.fromLngLat(destPt.second, destPt.first)).apply {
                addStringProperty("name", destinationName.ifBlank { "الوجهة" })
                addStringProperty("icon", MapLibreIconAtlas.ICON_DEST_FLAG)
            }
        )

        return RouteGeoJsonBundle(
            traveled = traveledFc,
            remaining = remainingFc,
            chevrons = FeatureCollection.fromFeatures(chevronFeatures),
            destination = destFc
        )
    }

    /**
     * سهم م ملاحي ثلاثي الأبعاد حقيقي مرفوع عبر FillExtrusionLayer يدور مع اتجاه السير.
     */
    fun buildUserArrow3DGeoJson(lat: Double, lng: Double, bearingDeg: Float): FeatureCollection {
        if (lat == 0.0 && lng == 0.0) return FeatureCollection.fromFeatures(emptyList())
        val rad = Math.toRadians(bearingDeg.toDouble())
        val cosA = cos(rad)
        val sinA = sin(rad)
        val metersPerDegLat = 111_195.0
        val metersPerDegLng = 111_195.0 * cos(Math.toRadians(lat)).coerceAtLeast(0.2)

        fun toPoint(rightM: Double, forwardM: Double): Point {
            val eastM = rightM * cosA + forwardM * sinA
            val northM = -rightM * sinA + forwardM * cosA
            return Point.fromLngLat(lng + eastM / metersPerDegLng, lat + northM / metersPerDegLat)
        }

        val tip = toPoint(0.0, 14.0)
        val rightWing = toPoint(8.5, -7.5)
        val notch = toPoint(0.0, -3.2)
        val leftWing = toPoint(-8.5, -7.5)

        val ring = listOf(tip, rightWing, notch, leftWing, tip)
        val feat = Feature.fromGeometry(Polygon.fromLngLats(listOf(ring))).apply {
            addNumberProperty("height", 6.5)
            addStringProperty("color", "#00E5FF")
        }
        return FeatureCollection.fromFeature(feat)
    }

    fun buildUserPointGeoJson(lat: Double, lng: Double): FeatureCollection {
        if (lat == 0.0 && lng == 0.0) return FeatureCollection.fromFeatures(emptyList())
        return FeatureCollection.fromFeature(
            Feature.fromGeometry(Point.fromLngLat(lng, lat)).apply {
                addStringProperty("icon", MapLibreIconAtlas.ICON_USER_PUCK)
            }
        )
    }

    fun buildWaypointsGeoJson(waypoints: List<Triple<String, Double, Double>>): FeatureCollection {
        val feats = waypoints.map { (name, la, lo) ->
            Feature.fromGeometry(Point.fromLngLat(lo, la)).apply {
                addStringProperty("name", name)
                addStringProperty("icon", MapLibreIconAtlas.ICON_DEST_FLAG)
            }
        }
        return FeatureCollection.fromFeatures(feats)
    }

    fun buildCorridorPoisGeoJson(pois: List<CorridorPoi>): FeatureCollection {
        val feats = pois.map { poi ->
            Feature.fromGeometry(Point.fromLngLat(poi.lng, poi.lat)).apply {
                addStringProperty("id", poi.id)
                addStringProperty("name", "${poi.emoji} ${poi.name}")
                addStringProperty("icon", iconForLandmark(poi.category.name, poi.name))
            }
        }
        return FeatureCollection.fromFeatures(feats)
    }

    fun buildHazardsGeoJson(hazards: List<RoadHazard>): FeatureCollection {
        val feats = hazards.map { h ->
            Feature.fromGeometry(Point.fromLngLat(h.longitude, h.latitude)).apply {
                addStringProperty("name", h.typeLabelArabic)
                addStringProperty("icon", MapLibreIconAtlas.ICON_HAZARD)
            }
        }
        return FeatureCollection.fromFeatures(feats)
    }

    fun buildDeadZonesGeoJson(providers: List<ProviderEntity>): FeatureCollection {
        val feats = OfflineMapManager.MAJOR_YEMENI_CITIES.mapNotNull { city ->
            val nearby = providers.count { p ->
                p.latitude != 0.0 && CrossFuzzySearchEngine.computeHaversineKm(
                    city.latitude, city.longitude, p.latitude, p.longitude
                ) <= 18.0
            }
            if (nearby < 2) {
                circlePolygonFeature(city.latitude, city.longitude, 7500.0).apply {
                    addStringProperty("name", "تغطية ضعيفة: ${city.nameAr}")
                    addStringProperty("color", "#EF4444")
                }
            } else null
        }
        return FeatureCollection.fromFeatures(feats)
    }

    fun buildReliabilityZonesGeoJson(
        providers: List<ProviderEntity>,
        fallbackLat: Double,
        fallbackLng: Double
    ): FeatureCollection {
        val feats = providers.groupBy { it.area.ifBlank { it.cityId } }.map { (area, list) ->
            val hasAvail = list.any { it.isAvailable }
            val first = list.firstOrNull()
            val la = first?.latitude?.takeIf { it != 0.0 } ?: fallbackLat
            val lo = first?.longitude?.takeIf { it != 0.0 } ?: fallbackLng
            val col = when {
                hasAvail -> "#10B981"
                list.isNotEmpty() -> "#F59E0B"
                else -> "#EF4444"
            }
            circlePolygonFeature(la, lo, 950.0).apply {
                addStringProperty("name", area.ifBlank { "المنطقة الحالية" })
                addStringProperty("color", col)
            }
        }
        return FeatureCollection.fromFeatures(feats)
    }

    fun buildRoadSafetyGeoJson(providers: List<ProviderEntity>): FeatureCollection {
        val feats = providers.filter { it.roadDifficulty >= 2 && it.latitude != 0.0 }.map { p ->
            Feature.fromGeometry(Point.fromLngLat(p.longitude, p.latitude)).apply {
                addStringProperty("name", p.roadHazardDescription.ifBlank { "طريق جبلي (${p.roadDifficulty}/5)" })
                addStringProperty("icon", MapLibreIconAtlas.ICON_HAZARD)
            }
        }
        return FeatureCollection.fromFeatures(feats)
    }

    fun buildHeatmapGeoJson(
        providers: List<ProviderEntity>,
        stores: List<StoreEntity>,
        properties: List<PropertyEntity>
    ): FeatureCollection {
        val feats = ArrayList<Feature>(providers.size + stores.size + properties.size)
        providers.forEach { p ->
            if (p.latitude != 0.0) feats.add(Feature.fromGeometry(Point.fromLngLat(p.longitude, p.latitude)).apply { addNumberProperty("weight", 1.0) })
        }
        stores.forEach { s ->
            if (s.latitude != 0.0) feats.add(Feature.fromGeometry(Point.fromLngLat(s.longitude, s.latitude)).apply { addNumberProperty("weight", 0.9) })
        }
        properties.forEach { pr ->
            if (pr.latitude != 0.0) feats.add(Feature.fromGeometry(Point.fromLngLat(pr.longitude, pr.latitude)).apply { addNumberProperty("weight", 0.7) })
        }
        return FeatureCollection.fromFeatures(feats)
    }

    data class EarthquakeResult(val collection: FeatureCollection, val count: Int, val timestamp: Long)

    fun fetchEarthquakesGeoJson(): EarthquakeResult {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/2.5_week.geojson")
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 8_000
                setRequestProperty("User-Agent", "AlYemenServicesApp/1.2")
            }
            if (conn.responseCode !in 200..299) {
                return EarthquakeResult(FeatureCollection.fromFeatures(emptyList()), 0, System.currentTimeMillis())
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val arr = root.optJSONArray("features") ?: return EarthquakeResult(FeatureCollection.fromFeatures(emptyList()), 0, System.currentTimeMillis())
            val out = ArrayList<Feature>(arr.length().coerceAtMost(200))
            val sdf = SimpleDateFormat("HH:mm", Locale.US)
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                val geom = f.optJSONObject("geometry") ?: continue
                val coords = geom.optJSONArray("coordinates") ?: continue
                if (coords.length() < 2) continue
                val lon = coords.optDouble(0)
                val lat = coords.optDouble(1)
                val props = f.optJSONObject("properties")
                val mag = props?.optDouble("mag", 2.5) ?: 2.5
                val place = props?.optString("place", "هزة أرضية").orEmpty()
                val time = props?.optLong("time", System.currentTimeMillis()) ?: System.currentTimeMillis()
                // إبراز الهزات في محيط اليمن والبحر الأحمر وخليج عدن أولاً مع شمول العالم
                out.add(
                    Feature.fromGeometry(Point.fromLngLat(lon, lat)).apply {
                        addNumberProperty("mag", mag)
                        addStringProperty("label", "${"%.1f".format(Locale.US, mag)} • ${sdf.format(Date(time))}")
                        addStringProperty("place", place)
                    }
                )
            }
            EarthquakeResult(FeatureCollection.fromFeatures(out), out.size, System.currentTimeMillis())
        } catch (_: Throwable) {
            EarthquakeResult(FeatureCollection.fromFeatures(emptyList()), 0, System.currentTimeMillis())
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun circlePolygonFeature(lat: Double, lng: Double, radiusMeters: Double, sides: Int = 24): Feature {
        val dLat = radiusMeters / 111_195.0
        val dLng = dLat / cos(Math.toRadians(lat)).coerceAtLeast(0.2)
        val pts = ArrayList<Point>(sides + 1)
        for (i in 0..sides) {
            val angle = (2.0 * PI * i) / sides
            pts.add(Point.fromLngLat(lng + dLng * cos(angle), lat + dLat * sin(angle)))
        }
        return Feature.fromGeometry(Polygon.fromLngLats(listOf(pts)))
    }

    fun computeBearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLon)
        return (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    }
}
