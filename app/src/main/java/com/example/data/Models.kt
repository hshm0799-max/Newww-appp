package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MeterMode(val label: String) {
    MANUAL_LOG("Manual Log"),
    SMART_METER("Smart Meter Check");

    companion object {
        fun fromRaw(raw: String?): MeterMode =
            entries.firstOrNull { it.name == raw } ?: MANUAL_LOG
    }
}

enum class WaterCategory(val label: String, val benchmarkPerUseLiters: Int) {
    BATHROOM("Bathroom", 40),
    KITCHEN("Kitchen", 25),
    LAUNDRY("Laundry", 65),
    GARDEN("Garden", 20),
    DRINKING("Drinking / RO", 8),
    CLEANING("Cleaning", 25),
    TANK_REFILL("Tank Refill", 250);

    companion object {
        fun fromRaw(raw: String?): WaterCategory =
            entries.firstOrNull { it.name == raw } ?: BATHROOM
    }
}

enum class LogSource(val label: String) {
    MANUAL("Manual Entry"),
    QUICK_TAP("Quick Log"),
    METER_CHECK("Meter Check");

    companion object {
        fun fromRaw(raw: String?): LogSource =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class LeakSeverity(val label: String, val rank: Int) {
    LOW("Low", 1),
    MEDIUM("Medium", 2),
    HIGH("High", 3),
    CRITICAL("Critical", 4);

    companion object {
        fun fromRaw(raw: String?): LeakSeverity =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class AlertStatus(val label: String) {
    OPEN("Open"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed");

    companion object {
        fun fromRaw(raw: String?): AlertStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class BadgeTier(val label: String, val minMonthlySavings: Int) {
    STARTER("Drop Starter", 0),
    SAVER("Aqua Saver", 1000),
    GUARDIAN("Jal Guardian", 3000),
    CHAMPION("City Champion", 6000);

    companion object {
        fun fromRaw(raw: String?): BadgeTier =
            entries.firstOrNull { it.name == raw } ?: STARTER

        fun forSavings(monthlySavingsLiters: Int): BadgeTier = when {
            monthlySavingsLiters >= 6000 -> CHAMPION
            monthlySavingsLiters >= 3000 -> GUARDIAN
            monthlySavingsLiters >= 1000 -> SAVER
            else -> STARTER
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val city: String = "Bengaluru",
    val locality: String = "",
    val householdMembers: Int = 4,
    val dailyGoalLiters: Int = 440,
    val meterMode: String = MeterMode.MANUAL_LOG.name,
    val totalLitersUsed: Int = 0,
    val totalLitersSaved: Int = 0,
    val streakDays: Int = 0,
    val activeLeaksCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WaterLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = WaterCategory.BATHROOM.name,
    val liters: Int = 0,
    val flowRateLpm: Double? = null,
    val note: String? = null,
    val dayKey: String = "",
    val source: String = LogSource.MANUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeakAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val location: String = "",
    val severity: String = LeakSeverity.MEDIUM.name,
    val estimatedLossLph: Int = 1,
    val status: String = AlertStatus.OPEN.name,
    val detectionReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val resolvedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val visibility: String = "PUBLIC",
    val displayName: String = "",
    val city: String = "Bengaluru",
    val locality: String = "",
    val householdMembers: Int = 4,
    val monthlySavingsLiters: Int = 0,
    val efficiencyPct: Int = 0,
    val streakDays: Int = 0,
    val badgeTier: String = BadgeTier.STARTER.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ViralKit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoName: String = "",
    val language: String = "Hinglish",
    val viralTopic: String = "",
    val viralScore: Int = 0,
    val contentSummary: String = "",
    val ytTitle: String = "",
    val ytAltTitle: String = "",
    val ytHook: String = "",
    val ytDescription: String = "",
    val ytHashtags: String = "",
    val ytBestTime: String = "",
    val ytStrategy: String = "",
    val igHook: String = "",
    val igCaption: String = "",
    val igHashtags: String = "",
    val igCoverTip: String = "",
    val igBestTime: String = "",
    val igStrategy: String = "",
    val fbHeadline: String = "",
    val fbPost: String = "",
    val fbHashtags: String = "",
    val fbBestTime: String = "",
    val fbStrategy: String = "",
    val growthChecklist: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class QuickLogPreset(
    val id: String,
    val label: String,
    val category: WaterCategory,
    val liters: Int,
    val flowRateLpm: Double
)

data class ConservationTip(
    val title: String,
    val description: String,
    val savingsEstimate: String
)

object IndiaWaterCatalog {
    const val CPHEEO_LPCD_BENCHMARK = 135 // Standard urban India liters per capita per day
    const val RECOMMENDED_LPCD_GOAL = 110
    const val WATER_TANKER_LITERS = 6000  // Typical urban India private water tanker
    const val AVG_TARIFF_INR_PER_LITER = 0.08 // Blended municipal + tanker cost estimate

    val cities: List<String> = listOf(
        "Bengaluru",
        "Chennai",
        "Delhi",
        "Mumbai",
        "Pune",
        "Hyderabad",
        "Jaipur",
        "Kolkata",
        "Ahmedabad",
        "Gurugram"
    )

    val fixtureLocations: List<String> = listOf(
        "Bathroom Cistern",
        "Kitchen Sink",
        "Overhead Tank",
        "Balcony Tap",
        "Washing Machine Inlet",
        "RO Purifier Line",
        "Main Supply Pipe",
        "Garden Hose"
    )

    val quickPresets: List<QuickLogPreset> = listOf(
        QuickLogPreset("bucket", "Bucket Bath", WaterCategory.BATHROOM, 20, 8.0),
        QuickLogPreset("shower", "Shower", WaterCategory.BATHROOM, 55, 11.0),
        QuickLogPreset("flush", "Flush", WaterCategory.BATHROOM, 8, 6.0),
        QuickLogPreset("dishes", "Dishes", WaterCategory.KITCHEN, 18, 6.5),
        QuickLogPreset("drinking", "RO / Drink", WaterCategory.DRINKING, 5, 2.0),
        QuickLogPreset("laundry", "Laundry", WaterCategory.LAUNDRY, 65, 12.0),
        QuickLogPreset("cleaning", "Mopping", WaterCategory.CLEANING, 15, 5.0),
        QuickLogPreset("garden", "Plants", WaterCategory.GARDEN, 12, 4.5)
    )

    val conservationTips: List<ConservationTip> = listOf(
        ConservationTip(
            title = "Fit 5 LPM tap aerators",
            description = "Simple brass aerators on kitchen and washbasin taps cut flow by up to 50% without losing pressure.",
            savingsEstimate = "Saves ~45 L/day"
        ),
        ConservationTip(
            title = "Reuse RO reject water",
            description = "Route your water purifier drain pipe to a bucket for mopping floors, pre-rinsing dishes, or watering plants.",
            savingsEstimate = "Saves ~25 L/day"
        ),
        ConservationTip(
            title = "Run the cistern dye test",
            description = "Add 4 drops of food color into your toilet tank. If color appears in the bowl within 15 minutes, replace the flapper.",
            savingsEstimate = "Prevents ~200 L/day loss"
        ),
        ConservationTip(
            title = "Switch to bucket baths",
            description = "Replacing a 10-minute shower with a 20 L bucket bath keeps households well under the 135 LPCD urban benchmark.",
            savingsEstimate = "Saves ~60 L/person"
        ),
        ConservationTip(
            title = "Check overhead float valves",
            description = "Stuck terrace tank float valves are the #1 hidden cause of apartment water loss during morning municipal supply.",
            savingsEstimate = "Prevents ~500 L/overflow"
        )
    )
}
