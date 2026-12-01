package com.serviseyem.data.community

import androidx.annotation.Keep
import java.util.UUID

@Keep
data class MicroGigEntity(
    val id: String = "gig_${UUID.randomUUID().toString().take(8)}",
    val title: String = "",
    val description: String = "",
    val creatorName: String = "",
    val creatorPhone: String = "",
    val city: String = "صنعاء",
    val price: Double = 0.0,
    val currency: String = "YER",
    val category: String = "مهارة / أسرة منتجة",
    val createdAt: Long = System.currentTimeMillis()
)

@Keep
data class TravelCompanionRoute(
    val id: String = "trip_${UUID.randomUUID().toString().take(8)}",
    val driverName: String = "",
    val driverPhone: String = "",
    val fromCity: String = "صنعاء",
    val toCity: String = "عدن",
    val departureTime: String = "",
    val seatsAvailable: Int = 2,
    val farePerSeat: Double = 0.0,
    val currency: String = "YER",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Keep
data class EnergyStationListing(
    val id: String = "eng_${UUID.randomUUID().toString().take(8)}",
    val name: String = "",
    val stationType: String = "طاقة شمسية وبطاريات", // مولد تجاري، طاقة شمسية، محطة شحن، غاز
    val city: String = "صنعاء",
    val neighborhood: String = "",
    val status: String = "متاح حالياً 🟢",
    val tariffInfo: String = "",
    val phone: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Keep
data class SuspendedGiftEntity(
    val id: String = "gift_${UUID.randomUUID().toString().take(8)}",
    val title: String = "",
    val donorName: String = "فاعل خير",
    val partnerName: String = "",
    val city: String = "صنعاء",
    val amountValue: Double = 0.0,
    val currency: String = "YER",
    val status: String = "OPEN", // OPEN, CLAIMED
    val claimedByName: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Keep
data class ServiceScoutEntity(
    val id: String = "scout_${UUID.randomUUID().toString().take(8)}",
    val name: String = "",
    val phone: String = "",
    val city: String = "صنعاء",
    val neighborhood: String = "",
    val bio: String = "",
    val status: String = "ACTIVE",
    val createdAt: Long = System.currentTimeMillis()
)
