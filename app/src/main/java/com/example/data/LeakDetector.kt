package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class DetectedLeakCandidate(
    val title: String,
    val location: String,
    val severity: LeakSeverity,
    val estimatedLossLph: Int,
    val detectionReason: String
)

data class DripCalculation(
    val dripsPerMinute: Int,
    val litersPerHour: Double,
    val litersPerDay: Double,
    val litersPerMonth: Int,
    val estimatedMonthlyCostInr: Int,
    val severity: LeakSeverity
)

data class OvernightCheckResult(
    val diffLiters: Int,
    val durationHours: Double,
    val lossLitersPerHour: Double,
    val isLeakDetected: Boolean,
    val severity: LeakSeverity,
    val candidate: DetectedLeakCandidate?
)

data class DailyUsagePoint(
    val dayKey: String,
    val label: String,
    val liters: Int
)

object LeakDetector {
    private val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val shortDayFormat = SimpleDateFormat("EEE", Locale.US)

    fun todayKey(): String = dayKeyFormat.format(Date())

    fun lastSevenDays(logs: List<WaterLog>): List<DailyUsagePoint> {
        val grouped = logs.groupBy { it.dayKey }.mapValues { (_, items) -> items.sumOf { it.liters } }
        val cal = Calendar.getInstance()
        val points = mutableListOf<DailyUsagePoint>()
        for (offset in 6 downTo 0) {
            val dayCal = cal.clone() as Calendar
            dayCal.add(Calendar.DAY_OF_YEAR, -offset)
            val key = dayKeyFormat.format(dayCal.time)
            val label = if (offset == 0) "Today" else shortDayFormat.format(dayCal.time).take(3)
            points.add(DailyUsagePoint(dayKey = key, label = label, liters = grouped[key] ?: 0))
        }
        return points
    }

    /**
     * Checks a newly logged water entry for abnormal flow rates or single-event spikes
     * relative to urban Indian fixture benchmarks.
     */
    fun analyzeLogEntry(
        category: WaterCategory,
        liters: Int,
        flowRateLpm: Double?,
        note: String?
    ): DetectedLeakCandidate? {
        if (flowRateLpm != null && flowRateLpm >= 18.0) {
            val severity = when {
                flowRateLpm >= 35.0 -> LeakSeverity.CRITICAL
                flowRateLpm >= 25.0 -> LeakSeverity.HIGH
                else -> LeakSeverity.MEDIUM
            }
            val estLoss = (flowRateLpm * 6).roundToInt().coerceIn(5, 500)
            return DetectedLeakCandidate(
                title = "Abnormal flow rate in ${category.label}",
                location = defaultLocationFor(category),
                severity = severity,
                estimatedLossLph = estLoss,
                detectionReason = "Recorded ${String.format(Locale.US, "%.1f", flowRateLpm)} L/min flow (above 18 L/min household norm)."
                    .take(160)
            )
        }

        val spikeThreshold = (category.benchmarkPerUseLiters * 2.8).roundToInt()
        if (category != WaterCategory.TANK_REFILL && liters >= spikeThreshold && liters >= 120) {
            val excess = (liters - category.benchmarkPerUseLiters).coerceAtLeast(10)
            val estLossLph = (excess / 2).coerceIn(8, 250)
            val severity = if (liters >= spikeThreshold * 1.6) LeakSeverity.HIGH else LeakSeverity.MEDIUM
            val contextNote = if (!note.isNullOrBlank()) " ($note)" else ""
            return DetectedLeakCandidate(
                title = "High consumption spike: ${category.label}",
                location = defaultLocationFor(category),
                severity = severity,
                estimatedLossLph = estLossLph,
                detectionReason = "$liters L logged vs ${category.benchmarkPerUseLiters} L typical use$contextNote. Check valve or cistern."
                    .take(160)
            )
        }
        return null
    }

    /**
     * Evaluates zero-usage overnight meter readings (e.g., 11:00 PM to 5:00 AM).
     * Any flow above 5 L/hr indicates a likely silent cistern or pipe leak.
     */
    fun analyzeOvernightMeter(
        nightReadingLiters: Int,
        morningReadingLiters: Int,
        durationHours: Double,
        location: String
    ): OvernightCheckResult {
        val safeHours = durationHours.coerceIn(1.0, 24.0)
        val diff = (morningReadingLiters - nightReadingLiters).coerceAtLeast(0)
        val lossPerHour = diff / safeHours
        val severity = when {
            lossPerHour >= 40.0 -> LeakSeverity.CRITICAL
            lossPerHour >= 15.0 -> LeakSeverity.HIGH
            lossPerHour >= 6.0 -> LeakSeverity.MEDIUM
            else -> LeakSeverity.LOW
        }
        val detected = lossPerHour >= 4.0 && diff >= 12
        val candidate = if (detected) {
            val lphInt = lossPerHour.roundToInt().coerceIn(1, 1000)
            DetectedLeakCandidate(
                title = "Overnight flow detected ($lphInt L/hr)",
                location = location.ifBlank { "Main Supply Pipe" }.take(50),
                severity = severity,
                estimatedLossLph = lphInt,
                detectionReason = "$diff L consumed during ${String.format(Locale.US, "%.1f", safeHours)}h overnight check."
                    .take(160)
            )
        } else {
            null
        }
        return OvernightCheckResult(
            diffLiters = diff,
            durationHours = safeHours,
            lossLitersPerHour = lossPerHour,
            isLeakDetected = detected,
            severity = severity,
            candidate = candidate
        )
    }

    /**
     * Computes real water waste from a dripping tap/cistern using standard 0.05 mL per drop.
     */
    fun calculateDripLoss(dripsPerMinute: Int): DripCalculation {
        val safeDrips = dripsPerMinute.coerceIn(0, 300)
        val litersPerHour = (safeDrips * 60 * 0.05) / 1000.0
        val litersPerDay = litersPerHour * 24.0
        val litersPerMonth = (litersPerDay * 30.0).roundToInt()
        val costInr = (litersPerMonth * IndiaWaterCatalog.AVG_TARIFF_INR_PER_LITER).roundToInt()
        val severity = when {
            safeDrips >= 90 -> LeakSeverity.CRITICAL
            safeDrips >= 45 -> LeakSeverity.HIGH
            safeDrips >= 18 -> LeakSeverity.MEDIUM
            else -> LeakSeverity.LOW
        }
        return DripCalculation(
            dripsPerMinute = safeDrips,
            litersPerHour = litersPerHour,
            litersPerDay = litersPerDay,
            litersPerMonth = litersPerMonth,
            estimatedMonthlyCostInr = costInr,
            severity = severity
        )
    }

    fun computeEfficiencyPct(todayUsed: Int, members: Int): Int {
        val benchmark = (members.coerceAtLeast(1) * IndiaWaterCatalog.CPHEEO_LPCD_BENCHMARK)
        if (todayUsed <= 0) return 0
        val ratio = (benchmark - todayUsed).toDouble() / benchmark.toDouble()
        // 0 usage -> unused; at benchmark -> 50%; 35% below benchmark -> 85%+
        return (50.0 + ratio * 100.0).roundToInt().coerceIn(5, 100)
    }

    fun computeMonthlyProjectedSavings(
        logs: List<WaterLog>,
        members: Int,
        bonusLeakSavingsLiters: Int
    ): Int {
        val benchmarkPerDay = members.coerceAtLeast(1) * IndiaWaterCatalog.CPHEEO_LPCD_BENCHMARK
        val grouped = logs.groupBy { it.dayKey }.mapValues { (_, items) -> items.sumOf { it.liters } }
        if (grouped.isEmpty()) return bonusLeakSavingsLiters.coerceAtLeast(0)
        val savedDaysSum = grouped.values.sumOf { dayTotal ->
            (benchmarkPerDay - dayTotal).coerceAtLeast(0)
        }
        val total = savedDaysSum + bonusLeakSavingsLiters
        return total.coerceIn(0, 1_000_000)
    }

    fun formatInr(amount: Int): String = "₹$amount"

    fun formatLiters(liters: Int): String = when {
        liters >= 100_000 -> String.format(Locale.US, "%.1fL L", liters / 100000.0)
        liters >= 10_000 -> String.format(Locale.US, "%.1fk L", liters / 1000.0)
        else -> "$liters L"
    }

    private fun defaultLocationFor(category: WaterCategory): String = when (category) {
        WaterCategory.BATHROOM -> "Bathroom Cistern"
        WaterCategory.KITCHEN -> "Kitchen Sink"
        WaterCategory.LAUNDRY -> "Washing Machine Inlet"
        WaterCategory.GARDEN -> "Garden Hose"
        WaterCategory.DRINKING -> "RO Purifier Line"
        WaterCategory.CLEANING -> "Balcony Tap"
        WaterCategory.TANK_REFILL -> "Overhead Tank"
    }
}
