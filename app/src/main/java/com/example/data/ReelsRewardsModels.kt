package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.min

enum class ReelCategory(val label: String, val defaultHashtags: String) {
    WATER_SAVING("Water Saving Tip", "#JalRaksha #SaveWater #EcoTips"),
    HOTEL_REVIEW("Hotel Review", "#EcoHotel #HotelReview #TravelIndia"),
    FOOD_DINING("Food & Dining", "#FoodReels #RestaurantIndia #Tasty"),
    ECO_CHALLENGE("Eco Challenge", "#GreenChallenge #ZeroWaste #India"),
    ROOM_TOUR("Room & Suite Tour", "#RoomTour #Staycation #Hospitality");

    companion object {
        fun fromRaw(raw: String?): ReelCategory =
            entries.firstOrNull { it.name == raw } ?: WATER_SAVING
    }
}

enum class RewardTxType(val label: String) {
    EARN_REEL("Reel Earned"),
    REDEEM_BOOKING("Booking Discount"),
    REFUND_BOOKING("Cancel Refund");

    companion object {
        fun fromRaw(raw: String?): RewardTxType =
            entries.firstOrNull { it.name == raw } ?: EARN_REEL
    }
}

enum class BookingType(val label: String, val gstPct: Int) {
    HOTEL_ROOM("Hotel Room Stay", 12),
    RESTAURANT_TABLE("Restaurant Table", 5);

    companion object {
        fun fromRaw(raw: String?): BookingType =
            entries.firstOrNull { it.name == raw } ?: HOTEL_ROOM
    }
}

enum class BookingStatus(val label: String) {
    CONFIRMED("Confirmed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): BookingStatus =
            entries.firstOrNull { it.name == raw } ?: CONFIRMED
    }
}

@Keep
@IgnoreExtraProperties
data class ReelEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val caption: String = "",
    val category: String = ReelCategory.WATER_SAVING.name,
    val hashtags: String = "",
    val durationSec: Int = 15,
    val videoName: String = "",
    val pointsEarned: Int = 50,
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RewardWallet(
    @DocumentId val id: String = "summary",
    val userId: String = "",
    val balancePoints: Int = 0,
    val totalEarned: Int = 0,
    val totalRedeemed: Int = 0,
    val reelsCount: Int = 0,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PointTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txType: String = RewardTxType.EARN_REEL.name,
    val points: Int = 0,
    val title: String = "",
    val rupeeValue: Int = 0,
    val dayKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BookingRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bookingType: String = BookingType.HOTEL_ROOM.name,
    val itemName: String = "",
    val guestName: String = "",
    val dateKey: String = "",
    val timeSlot: String = "",
    val guestsOrNights: Int = 1,
    val baseAmountInr: Int = 0,
    val pointsUsed: Int = 0,
    val discountInr: Int = 0,
    val gstInr: Int = 0,
    val finalAmountInr: Int = 0,
    val status: String = BookingStatus.CONFIRMED.name,
    val bookingCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class BookingOption(
    val title: String,
    val bookingType: BookingType,
    val unitPriceInr: Int,
    val subtitle: String
)

data class BookingPriceBreakdown(
    val baseAmountInr: Int,
    val maxUsablePoints: Int,
    val pointsUsed: Int,
    val discountInr: Int,
    val gstInr: Int,
    val finalAmountInr: Int
)

object RewardsCalculator {
    // 10 Points = ₹5 OFF (1 Point = ₹0.50 discount)
    const val POINTS_PER_FIVE_RUPEES = 10
    const val BASE_REEL_POINTS = 50
    const val DURATION_BONUS_POINTS = 25 // for 10s–60s ideal reel length
    const val CAPTION_BONUS_POINTS = 25  // for writing caption & hashtags

    fun pointsToRupees(points: Int): Int =
        (points.coerceAtLeast(0) / 2)

    fun calculateReelPoints(durationSec: Int, caption: String, hashtags: String): Int {
        var total = BASE_REEL_POINTS
        if (durationSec in 10..60) total += DURATION_BONUS_POINTS
        if (caption.trim().length >= 8 && hashtags.trim().contains("#")) total += CAPTION_BONUS_POINTS
        return total.coerceIn(10, 150)
    }

    fun calculateBookingBreakdown(
        bookingType: BookingType,
        baseAmountInr: Int,
        availablePoints: Int,
        applyPointsDiscount: Boolean
    ): BookingPriceBreakdown {
        val safeBase = baseAmountInr.coerceAtLeast(0)
        // Cap discount at 50% of booking subtotal so checkout stays realistic
        val maxDiscountInr = safeBase / 2
        val maxUsablePointsByCap = maxDiscountInr * 2
        val usablePoints = min(availablePoints.coerceAtLeast(0), maxUsablePointsByCap)
        // Round down to even points so 2 pts = ₹1 exact integer math
        val evenUsablePoints = (usablePoints / 2) * 2
        val pointsUsed = if (applyPointsDiscount) evenUsablePoints else 0
        val discountInr = pointsUsed / 2
        val discountedSubtotal = (safeBase - discountInr).coerceAtLeast(0)
        val gstInr = (discountedSubtotal * bookingType.gstPct) / 100
        return BookingPriceBreakdown(
            baseAmountInr = safeBase,
            maxUsablePoints = evenUsablePoints,
            pointsUsed = pointsUsed,
            discountInr = discountInr,
            gstInr = gstInr,
            finalAmountInr = discountedSubtotal + gstInr
        )
    }

    val bookingCatalog: List<BookingOption> = listOf(
        BookingOption("Standard Eco Room", BookingType.HOTEL_ROOM, 1800, "Per night • Low-flow bath & RO water"),
        BookingOption("Deluxe Courtyard Suite", BookingType.HOTEL_ROOM, 2800, "Per night • Balcony view & eco linen"),
        BookingOption("Family Heritage Room", BookingType.HOTEL_ROOM, 3600, "Per night • Sleeps up to 4 guests"),
        BookingOption("Window Dining Table", BookingType.RESTAURANT_TABLE, 400, "Cover booking credit • Up to 4 guests"),
        BookingOption("Family Booth Reservation", BookingType.RESTAURANT_TABLE, 600, "Cover booking credit • Up to 6 guests"),
        BookingOption("Courtyard Dinner Table", BookingType.RESTAURANT_TABLE, 800, "Priority seating • Romantic evening")
    )

    val hotelTimeSlots: List<String> = listOf("12:00 PM Check-in", "2:00 PM Check-in", "4:00 PM Check-in", "6:00 PM Late")
    val diningTimeSlots: List<String> = listOf("1:00 PM Lunch", "2:30 PM Lunch", "7:30 PM Dinner", "9:00 PM Dinner")
}
