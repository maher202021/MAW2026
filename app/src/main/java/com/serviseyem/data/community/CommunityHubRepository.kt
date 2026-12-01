package com.serviseyem.data.community

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/**
 * 🌐 CommunityHubRepository
 * طبقة البيانات السحابية لمجتمع اليمن التعاوني:
 * الأعمال الحرة السريعة، رفيق السفر، شبكة الطاقة، الهدية المعلقة، وسفراء الخدمة.
 */
class CommunityHubRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    suspend fun fetchMicroGigs(): Result<List<MicroGigEntity>> = runCatching {
        db.collection("micro_gigs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .get().await().toObjects(MicroGigEntity::class.java)
    }

    suspend fun publishMicroGig(item: MicroGigEntity): Result<Unit> = runCatching {
        db.collection("micro_gigs").document(item.id).set(item).await()
    }

    suspend fun fetchTravelRoutes(): Result<List<TravelCompanionRoute>> = runCatching {
        db.collection("travel_routes")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .get().await().toObjects(TravelCompanionRoute::class.java)
    }

    suspend fun publishTravelRoute(route: TravelCompanionRoute): Result<Unit> = runCatching {
        db.collection("travel_routes").document(route.id).set(route).await()
    }

    suspend fun fetchEnergyStations(): Result<List<EnergyStationListing>> = runCatching {
        db.collection("energy_stations")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(40)
            .get().await().toObjects(EnergyStationListing::class.java)
    }

    suspend fun publishEnergyStation(station: EnergyStationListing): Result<Unit> = runCatching {
        db.collection("energy_stations").document(station.id).set(station).await()
    }

    suspend fun fetchSuspendedGifts(): Result<List<SuspendedGiftEntity>> = runCatching {
        db.collection("suspended_gifts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .get().await().toObjects(SuspendedGiftEntity::class.java)
    }

    suspend fun publishSuspendedGift(gift: SuspendedGiftEntity): Result<Unit> = runCatching {
        db.collection("suspended_gifts").document(gift.id).set(gift).await()
    }

    suspend fun claimSuspendedGift(giftId: String, claimantName: String): Result<Unit> = runCatching {
        db.collection("suspended_gifts").document(giftId).update(
            mapOf("status" to "CLAIMED", "claimedByName" to claimantName.ifBlank { "مستفيد" })
        ).await()
    }

    suspend fun fetchServiceScouts(): Result<List<ServiceScoutEntity>> = runCatching {
        db.collection("service_scouts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .get().await().toObjects(ServiceScoutEntity::class.java)
    }

    suspend fun registerServiceScout(scout: ServiceScoutEntity): Result<Unit> = runCatching {
        db.collection("service_scouts").document(scout.id).set(scout).await()
    }
}
