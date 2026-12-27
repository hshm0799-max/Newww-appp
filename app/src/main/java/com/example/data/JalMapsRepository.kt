package com.example.data

import com.example.security.SecurityGuard
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class JalMapsRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use JalMaps & Rides.")

    private fun userRef(uid: String) = db.collection("users").document(uid)
    private fun placesCol(uid: String) = userRef(uid).collection("saved_places")
    private fun ridesCol(uid: String) = userRef(uid).collection("ride_bookings")
    private fun walletRef(uid: String) = userRef(uid).collection("reward_wallet").document("summary")
    private fun txCol(uid: String) = userRef(uid).collection("point_transactions")

    fun observeSavedPlaces(userId: String): Flow<List<SavedPlace>> = callbackFlow {
        val reg = placesCol(userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(SavedPlace::class.java) }
                    ?.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeRides(userId: String): Flow<List<RideBooking>> = callbackFlow {
        val reg = ridesCol(userId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents
                    ?.mapNotNull { it.toObject(RideBooking::class.java) }
                    ?.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    .orEmpty()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun savePlace(
        label: SavedPlaceLabel,
        title: String,
        address: String,
        lat: Double,
        lng: Double
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        val cleanTitle = SecurityGuard.sanitizeSingleLine(title, 60)
        val cleanAddress = SecurityGuard.sanitizeSingleLine(address, 180)
        require(cleanTitle.isNotEmpty()) { "Enter a name for this place." }
        require(cleanAddress.isNotEmpty()) { "Enter an address." }
        require(lat in -90.0..90.0 && lng in -180.0..180.0) { "Invalid GPS coordinates." }
        placesCol(uid).document().set(
            hashMapOf(
                "userId" to uid,
                "label" to label.name,
                "title" to cleanTitle,
                "address" to cleanAddress,
                "lat" to lat,
                "lng" to lng,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun deletePlace(placeId: String): Result<Unit> = runCatching {
        val uid = requireUid()
        placesCol(uid).document(placeId).delete().await()
    }

    suspend fun bookRideWithPoints(
        estimate: RideFareEstimate,
        pickup: MapPoint,
        drop: MapPoint
    ): Result<RideBooking> = runCatching {
        val uid = requireUid()
        val dayKey = LeakDetector.todayKey()
        val rideCode = "JR-${Random.nextInt(1000, 9999)}"
        val rideDocRef = ridesCol(uid).document()
        val wRef = walletRef(uid)
        val txRef = txCol(uid).document()

        val cleanPickup = SecurityGuard.sanitizeSingleLine(pickup.label, 100).ifBlank { "Pickup" }
        val cleanDrop = SecurityGuard.sanitizeSingleLine(drop.label, 100).ifBlank { "Destination" }

        db.runTransaction { tx ->
            var ptsUsed = 0
            var discInr = 0

            if (estimate.pointsUsed > 0) {
                val wSnap = tx.get(wRef)
                val bal = (wSnap.getLong("balancePoints") ?: 0L).toInt().coerceAtLeast(0)
                val redeemed = (wSnap.getLong("totalRedeemed") ?: 0L).toInt().coerceAtLeast(0)
                val maxCapPts = (estimate.baseFareInr / 2) * 2
                ptsUsed = (minOf(bal, estimate.pointsUsed, maxCapPts) / 2) * 2
                discInr = ptsUsed / 2

                if (ptsUsed > 0) {
                    tx.update(
                        wRef,
                        hashMapOf<String, Any>(
                            "balancePoints" to (bal - ptsUsed),
                            "totalRedeemed" to (redeemed + ptsUsed),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        txRef,
                        hashMapOf(
                            "userId" to uid,
                            "txType" to RewardTxType.REDEEM_BOOKING.name,
                            "points" to ptsUsed,
                            "title" to "Ride $rideCode (${estimate.vehicle.title})".take(100),
                            "rupeeValue" to discInr,
                            "dayKey" to dayKey,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            val finalFare = (estimate.baseFareInr - discInr).coerceAtLeast(0)
            tx.set(
                rideDocRef,
                hashMapOf(
                    "userId" to uid,
                    "rideCode" to rideCode,
                    "vehicleType" to estimate.vehicle.name,
                    "pickupLabel" to cleanPickup,
                    "pickupLat" to pickup.lat,
                    "pickupLng" to pickup.lng,
                    "dropLabel" to cleanDrop,
                    "dropLat" to drop.lat,
                    "dropLng" to drop.lng,
                    "distanceKm" to estimate.distanceKm,
                    "etaMins" to estimate.etaMins,
                    "baseFareInr" to estimate.baseFareInr,
                    "pointsUsed" to ptsUsed,
                    "discountInr" to discInr,
                    "finalFareInr" to finalFare,
                    "status" to RideStatus.SEARCHING.name,
                    "driverName" to "",
                    "vehicleNo" to "",
                    "dayKey" to dayKey,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            RideBooking(
                id = rideDocRef.id,
                userId = uid,
                rideCode = rideCode,
                vehicleType = estimate.vehicle.name,
                pickupLabel = cleanPickup,
                pickupLat = pickup.lat,
                pickupLng = pickup.lng,
                dropLabel = cleanDrop,
                dropLat = drop.lat,
                dropLng = drop.lng,
                distanceKm = estimate.distanceKm,
                etaMins = estimate.etaMins,
                baseFareInr = estimate.baseFareInr,
                pointsUsed = ptsUsed,
                discountInr = discInr,
                finalFareInr = finalFare,
                status = RideStatus.SEARCHING.name,
                dayKey = dayKey
            )
        }.await()
    }

    suspend fun advanceRideStatus(
        rideId: String,
        newStatus: RideStatus,
        driverName: String,
        vehicleNo: String
    ): Result<Unit> = runCatching {
        val uid = requireUid()
        ridesCol(uid).document(rideId).update(
            hashMapOf<String, Any>(
                "status" to newStatus.name,
                "driverName" to SecurityGuard.sanitizeSingleLine(driverName, 60),
                "vehicleNo" to SecurityGuard.sanitizeSingleLine(vehicleNo, 24),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun cancelRideAndRefundPoints(ride: RideBooking): Result<Int> = runCatching {
        val uid = requireUid()
        val rRef = ridesCol(uid).document(ride.id)
        val wRef = walletRef(uid)
        val txRef = txCol(uid).document()
        val dayKey = LeakDetector.todayKey()

        db.runTransaction { tx ->
            val snap = tx.get(rRef)
            val status = RideStatus.fromRaw(snap.getString("status"))
            require(status != RideStatus.CANCELLED && status != RideStatus.COMPLETED) {
                "This ride can no longer be cancelled."
            }
            val ptsToRefund = (snap.getLong("pointsUsed") ?: 0L).toInt().coerceAtLeast(0)

            tx.update(
                rRef,
                hashMapOf<String, Any>(
                    "status" to RideStatus.CANCELLED.name,
                    "driverName" to (snap.getString("driverName") ?: ""),
                    "vehicleNo" to (snap.getString("vehicleNo") ?: ""),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (ptsToRefund > 0) {
                val wSnap = tx.get(wRef)
                val bal = (wSnap.getLong("balancePoints") ?: 0L).toInt().coerceAtLeast(0)
                val redeemed = (wSnap.getLong("totalRedeemed") ?: 0L).toInt().coerceAtLeast(0)
                tx.update(
                    wRef,
                    hashMapOf<String, Any>(
                        "balancePoints" to (bal + ptsToRefund),
                        "totalRedeemed" to (redeemed - ptsToRefund).coerceAtLeast(0),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(
                    txRef,
                    hashMapOf(
                        "userId" to uid,
                        "txType" to RewardTxType.REFUND_BOOKING.name,
                        "points" to ptsToRefund,
                        "title" to "Refund: Ride ${ride.rideCode}".take(100),
                        "rupeeValue" to (ptsToRefund / 2),
                        "dayKey" to dayKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            ptsToRefund
        }.await()
    }
}
