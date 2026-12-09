package com.serviseyem.ui.screens.map.utils

/**
 * 🏙️ CityAliases
 * Map of Yemeni cities and governorates to their aliases, area names, and system codes.
 * Used by MapScreenFilters for resilient city matching across all Yemeni governorates.
 */
object CityAliases {
    val ALIASES: Map<String, List<String>> = mapOf(
        "صنعاء" to listOf("صنعاء", "sanaa", "ye_san", "1", "حدة", "السبعين", "التحرير", "الصافية", "شعوب", "الروضة"),
        "عدن" to listOf("عدن", "aden", "ye_ade", "2", "كريتر", "المعلا", "المنصورة", "الشيخ عثمان", "خور مكسر", "التواهي", "دار سعد", "البريقة"),
        "تعز" to listOf("تعز", "taiz", "ye_tai", "3", "الحوبان", "صالة", "المظفر", "القاهرة", "بير باشا"),
        "الحديدة" to listOf("الحديدة", "hodeidah", "ye_hud", "الحالي", "الميناء", "الحوك", "7 يوليو"),
        "إب" to listOf("إب", "ibb", "ye_ibb", "يريم", "العدين", "جبلة", "الظهار", "المشنة"),
        "حضرموت" to listOf("حضرموت", "المكلا", "mukalla", "سيئون", "ye_had", "الشحر", "تريم", "القطن"),
        "المكلا" to listOf("حضرموت", "المكلا", "mukalla", "سيئون", "ye_had", "الشحر"),
        "مأرب" to listOf("مأرب", "marib", "ye_mar", "المدينة", "الوادي", "صافر"),
        "ذمار" to listOf("ذمار", "dhamar", "ye_dha", "عنس", "هران"),
        "صعدة" to listOf("صعدة", "saada", "ye_saa"),
        "حجة" to listOf("حجة", "hajjah", "ye_haj"),
        "شبوة" to listOf("شبوة", "عتق", "shabwah", "ye_sha"),
        "المهرة" to listOf("المهرة", "الغيضة", "al-mahra", "ye_mah"),
        "أبين" to listOf("أبين", "زنجبار", "ابين", "ye_aby", "جعار"),
        "لحج" to listOf("لحج", "الحوطة", "lahj", "ye_lah"),
        "الضالع" to listOf("الضالع", "dhale", "ye_dha"),
        "البيضاء" to listOf("البيضاء", "al-bayda", "ye_bay", "رداع"),
        "عمران" to listOf("عمران", "amran", "ye_amr"),
        "المحويت" to listOf("المحويت", "al-mahweet", "ye_mah"),
        "ريمة" to listOf("ريمة", "raymah", "ye_ray"),
        "الجوف" to listOf("الجوف", "al-jawf", "ye_jaw"),
        "سقطرى" to listOf("سقطرى", "socotra", "ye_soc", "حديبو")
    )

    val DISTRICT_COORDINATES: Map<String, Pair<Double, Double>> = mapOf(
        "حدة" to (15.3186 to 44.1950),
        "السبعين" to (15.3250 to 44.2150),
        "التحرير" to (15.3526 to 44.2066),
        "الصافية" to (15.3370 to 44.2155),
        "شعوب" to (15.3670 to 44.2190),
        "الروضة" to (15.4240 to 44.2220),
        "كريتر" to (12.7795 to 45.0345),
        "المعلا" to (12.7870 to 44.9960),
        "المنصورة" to (12.8430 to 44.9980),
        "الشيخ عثمان" to (12.8660 to 45.0110),
        "خور مكسر" to (12.8150 to 45.0330),
        "التواهي" to (12.7710 to 44.9770),
        "دار سعد" to (12.8930 to 44.9970),
        "البريقة" to (12.7750 to 44.8750),
        "الحوبان" to (13.6090 to 44.0840),
        "صالة" to (13.5750 to 44.0350),
        "المظفر" to (13.5720 to 44.0080),
        "القاهرة" to (13.5820 to 44.0170),
        "بير باشا" to (13.5770 to 43.9910),
        "الحالي" to (14.8120 to 42.9690),
        "الميناء" to (14.8150 to 42.9380),
        "الحوك" to (14.7750 to 42.9610),
        "7 يوليو" to (14.7920 to 42.9760),
        "يريم" to (14.3000 to 44.3770),
        "العدين" to (13.9630 to 43.9640),
        "جبلة" to (13.9270 to 44.1470),
        "الظهار" to (13.9790 to 44.1710),
        "المشنة" to (13.9610 to 44.1850),
        "المكلا" to (14.5423 to 49.1242),
        "سيئون" to (15.9432 to 48.7871),
        "الشحر" to (14.7600 to 49.6070),
        "تريم" to (16.0530 to 49.0050),
        "القطن" to (15.8390 to 48.4630),
        "المدينة" to (15.4619 to 45.3242),
        "الوادي" to (15.4250 to 45.3550),
        "صافر" to (15.5630 to 45.7920),
        "عنس" to (14.4800 to 44.3600),
        "هران" to (14.5580 to 44.4050),
        "رداع" to (14.4150 to 44.8350),
        "جعار" to (13.2250 to 45.3050),
        "حديبو" to (12.6503 to 54.0189)
    )
}
