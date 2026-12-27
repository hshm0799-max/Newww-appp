package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class MapLayerMode(val label: String) {
    NORMAL("Default"),
    SATELLITE("Satellite"),
    HYBRID("Hybrid"),
    TERRAIN("Terrain")
}

enum class RideVehicleType(
    val title: String,
    val subtitle: String,
    val baseFareInr: Int,
    val perKmInr: Int,
    val avgSpeedKmh: Double,
    val seats: String
) {
    BIKE("Bike Taxi", "Fastest through traffic", 18, 6, 30.0, "1"),
    AUTO("Auto", "Everyday meter-free value", 30, 11, 24.0, "3"),
    MINI("Mini Cab", "Compact AC hatchback", 50, 14, 22.0, "4"),
    SEDAN("Prime Sedan", "Spacious & highway ready", 70, 18, 22.0, "4"),
    EV_CAB("Eco EV", "Zero-emission quiet ride", 55, 13, 23.0, "4");

    companion object {
        fun fromRaw(raw: String?): RideVehicleType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BIKE
    }
}

enum class RideStatus(val label: String) {
    SEARCHING("Finding Captain"),
    DRIVER_ASSIGNED("Captain Assigned"),
    ARRIVING("Arriving at Pickup"),
    ON_TRIP("On the Way"),
    COMPLETED("Trip Completed"),
    CANCELLED("Cancelled");

    val isTerminal: Boolean get() = this == COMPLETED || this == CANCELLED

    companion object {
        fun fromRaw(raw: String?): RideStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SEARCHING
    }
}

enum class SavedPlaceLabel(val label: String) {
    HOME("Home"),
    HOTEL("Hotel"),
    WORK("Work"),
    FAVORITE("Saved");

    companion object {
        fun fromRaw(raw: String?): SavedPlaceLabel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: FAVORITE
    }
}

data class MapPoint(
    val label: String,
    val address: String,
    val lat: Double,
    val lng: Double
)

@Keep
@IgnoreExtraProperties
data class SavedPlace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = SavedPlaceLabel.FAVORITE.name,
    val title: String = "",
    val address: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RideBooking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rideCode: String = "",
    val vehicleType: String = RideVehicleType.BIKE.name,
    val pickupLabel: String = "",
    val pickupLat: Double = 0.0,
    val pickupLng: Double = 0.0,
    val dropLabel: String = "",
    val dropLat: Double = 0.0,
    val dropLng: Double = 0.0,
    val distanceKm: Double = 1.0,
    val etaMins: Int = 5,
    val baseFareInr: Int = 0,
    val pointsUsed: Int = 0,
    val discountInr: Int = 0,
    val finalFareInr: Int = 0,
    val status: String = RideStatus.SEARCHING.name,
    val driverName: String = "",
    val vehicleNo: String = "",
    val dayKey: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

data class RideFareEstimate(
    val vehicle: RideVehicleType,
    val distanceKm: Double,
    val etaMins: Int,
    val baseFareInr: Int,
    val maxUsablePoints: Int,
    val pointsUsed: Int,
    val discountInr: Int,
    val finalFareInr: Int
)

object JalMapsEngine {

    val defaultCenter = MapPoint(
        label = "MG Road Metro",
        address = "MG Road, Central Bengaluru, Karnataka",
        lat = 12.9756,
        lng = 77.6066
    )

    val defaultDrop = MapPoint(
        label = "Indiranagar 100ft Rd",
        address = "100 Feet Road, Indiranagar, Bengaluru",
        lat = 12.9784,
        lng = 77.6408
    )

    val presetPlaces: List<MapPoint> = listOf(
        defaultCenter,
        defaultDrop,
        MapPoint("Kempegowda Airport", "Devanahalli, Bengaluru", 13.1986, 77.7066),
        MapPoint("Koramangala 5th Block", "Sony Signal, Bengaluru", 12.9352, 77.6245),
        MapPoint("Electronic City Phase 1", "Hosur Road, Bengaluru", 12.8452, 77.6602),
        MapPoint("India Gate", "Kartavya Path, New Delhi", 28.6129, 77.2295),
        MapPoint("Gateway of India", "Apollo Bandar, Colaba, Mumbai", 18.9220, 72.8347),
        MapPoint("Hawa Mahal", "Badi Choupad, Jaipur", 26.9239, 75.8267),
        MapPoint("Charminar", "Old City, Hyderabad", 17.3616, 78.4747),
        MapPoint("Marina Beach", "Triplicane, Chennai", 13.0500, 80.2824)
    )

    val sampleCaptains: List<Pair<String, String>> = listOf(
        "Ramesh Kumar" to "KA-01-EQ-4821",
        "Imran Sheikh" to "KA-05-MJ-9104",
        "Suresh Gowda" to "KA-03-HK-2276",
        "Arjun Nair" to "KA-04-NP-6632",
        "Deepak Verma" to "KA-51-AB-3390"
    )

    fun hasValidMapsApiKey(rawKey: String?): Boolean {
        val k = rawKey?.trim().orEmpty()
        return k.length >= 16 && !k.contains("DEFAULT_VALUE") && !k.startsWith("$")
    }

    fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        val c = 2 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return r * c
    }

    fun roadDistanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val straight = haversineKm(lat1, lng1, lat2, lng2)
        val road = (straight * 1.28).coerceIn(0.5, 495.0)
        return (road * 10.0).roundToInt() / 10.0
    }

    fun estimateRide(
        vehicle: RideVehicleType,
        pickup: MapPoint,
        drop: MapPoint,
        availablePoints: Int,
        applyPointsDiscount: Boolean
    ): RideFareEstimate {
        val distKm = roadDistanceKm(pickup.lat, pickup.lng, drop.lat, drop.lng)
        val etaMins = ((distKm / vehicle.avgSpeedKmh) * 60.0 + 3.0).roundToInt().coerceIn(2, 600)
        val baseFare = (vehicle.baseFareInr + distKm * vehicle.perKmInr).roundToInt().coerceIn(10, 50000)

        val maxDiscountInr = baseFare / 2
        val maxPtsByCap = maxDiscountInr * 2
        val usablePts = min(availablePoints.coerceAtLeast(0), maxPtsByCap)
        val evenUsablePts = (usablePts / 2) * 2
        val pointsUsed = if (applyPointsDiscount) evenUsablePts else 0
        val discountInr = pointsUsed / 2

        return RideFareEstimate(
            vehicle = vehicle,
            distanceKm = distKm,
            etaMins = etaMins,
            baseFareInr = baseFare,
            maxUsablePoints = evenUsablePts,
            pointsUsed = pointsUsed,
            discountInr = discountInr,
            finalFareInr = (baseFare - discountInr).coerceAtLeast(0)
        )
    }

    fun buildGoogleMapsPlaceUrl(lat: Double, lng: Double): String =
        String.format(Locale.US, "https://www.google.com/maps/search/?api=1&query=%.6f,%.6f", lat, lng)

    fun buildGoogleMapsGeoUri(lat: Double, lng: Double, label: String): String {
        val encoded = runCatching { URLEncoder.encode(label.take(60), "UTF-8") }.getOrDefault("")
        return String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", lat, lng, lat, lng, encoded)
    }

    fun buildGoogleMapsDirectionsUrl(pickup: MapPoint, drop: MapPoint, vehicle: RideVehicleType): String {
        val mode = when (vehicle) {
            RideVehicleType.BIKE -> "two_wheeler"
            else -> "driving"
        }
        return String.format(
            Locale.US,
            "https://www.google.com/maps/dir/?api=1&origin=%.6f,%.6f&destination=%.6f,%.6f&travelmode=%s",
            pickup.lat,
            pickup.lng,
            drop.lat,
            drop.lng,
            mode
        )
    }

    fun formatCoords(lat: Double, lng: Double): String =
        String.format(Locale.US, "%.4f° N, %.4f° E", lat, lng)
}
