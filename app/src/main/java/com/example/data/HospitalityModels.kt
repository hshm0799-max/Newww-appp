package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UnitType(val label: String) {
    ROOM("Guest Room"),
    TABLE("Dining Table"),
    ZONE("Utility / Kitchen Zone");

    companion object {
        fun fromRaw(raw: String?): UnitType =
            entries.firstOrNull { it.name == raw } ?: ROOM
    }
}

enum class UnitStatus(val label: String) {
    READY("Ready"),
    OCCUPIED("Occupied"),
    CLEANING("Cleaning"),
    MAINTENANCE("Maintenance");

    fun next(): UnitStatus = when (this) {
        READY -> OCCUPIED
        OCCUPIED -> CLEANING
        CLEANING -> READY
        MAINTENANCE -> READY
    }

    companion object {
        fun fromRaw(raw: String?): UnitStatus =
            entries.firstOrNull { it.name == raw } ?: READY
    }
}

enum class HotelDept(val label: String) {
    KITCHEN("Kitchen"),
    HOUSEKEEPING("Housekeeping"),
    WATER_UTILITY("Water & Plumbing"),
    FRONT_DESK("Front Desk"),
    SAFETY("Safety & FSSAI");

    companion object {
        fun fromRaw(raw: String?): HotelDept =
            entries.firstOrNull { it.name == raw } ?: KITCHEN
    }
}

enum class ChecklistShift(val label: String) {
    MORNING("Morning"),
    EVENING("Evening"),
    CLOSING("Closing");

    companion object {
        fun fromRaw(raw: String?): ChecklistShift =
            entries.firstOrNull { it.name == raw } ?: MORNING
    }
}

enum class ExpenseCategory(val label: String) {
    WATER_TANKER("Water Tanker"),
    ELECTRICITY("Electricity"),
    LPG_GAS("LPG / Gas"),
    GROCERIES("Kitchen Supplies"),
    LAUNDRY("Laundry"),
    MAINTENANCE("Maintenance"),
    STAFF("Staff / Ops"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

enum class TicketType(val label: String) {
    PLUMBING("Plumbing / Leak"),
    MAINTENANCE("AC / Equipment"),
    KITCHEN_OPS("Kitchen Issue"),
    HYGIENE("Hygiene / Pest"),
    SERVICE_DELAY("Service Delay"),
    GUEST_FEEDBACK("Guest Review");

    companion object {
        fun fromRaw(raw: String?): TicketType =
            entries.firstOrNull { it.name == raw } ?: MAINTENANCE
    }
}

enum class TicketStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    fun next(): TicketStatus = when (this) {
        OPEN -> IN_PROGRESS
        IN_PROGRESS -> RESOLVED
        RESOLVED -> OPEN
    }

    companion object {
        fun fromRaw(raw: String?): TicketStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class HotelUnit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val unitType: String = UnitType.ROOM.name,
    val code: String = "",
    val name: String = "",
    val status: String = UnitStatus.READY.name,
    val waterLitersToday: Int = 0,
    val coversOrGuests: Int = 0,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HotelChecklistItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dept: String = HotelDept.KITCHEN.name,
    val title: String = "",
    val shift: String = ChecklistShift.MORNING.name,
    val isDone: Boolean = false,
    val dayKey: String = "",
    val assignee: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HotelExpense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = ExpenseCategory.WATER_TANKER.name,
    val vendor: String = "",
    val amountInr: Int = 0,
    val gstPct: Int = 0,
    val quantityNote: String = "",
    val dayKey: String = "",
    val isPaid: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val totalWithGstInr: Int
        get() = amountInr + ((amountInr * gstPct) / 100)
}

@Keep
@IgnoreExtraProperties
data class HotelTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ticketType: String = TicketType.MAINTENANCE.name,
    val dept: String = HotelDept.WATER_UTILITY.name,
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val severity: String = LeakSeverity.MEDIUM.name,
    val status: String = TicketStatus.OPEN.name,
    val rating: Int? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val resolvedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HotelAiPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val problemSummary: String = "",
    val language: String = "Hinglish",
    val rootCause: String = "",
    val urgency: String = "MEDIUM",
    val monthlySavingsInr: Int = 0,
    val waterImpactLiters: Int = 0,
    val immediateSteps: String = "",
    val staffSop: String = "",
    val preventionTips: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class StarterUnitTemplate(
    val unitType: UnitType,
    val code: String,
    val name: String,
    val waterLitersToday: Int,
    val coversOrGuests: Int,
    val note: String
)

data class StarterChecklistTemplate(
    val dept: HotelDept,
    val title: String,
    val shift: ChecklistShift,
    val assignee: String
)

object HospitalityStarterPack {
    val unitTemplates: List<StarterUnitTemplate> = listOf(
        StarterUnitTemplate(UnitType.ROOM, "R-101", "Deluxe Room 101", 190, 2, "Low-flow aerator fitted"),
        StarterUnitTemplate(UnitType.ROOM, "R-102", "Family Suite 102", 280, 4, "Linen reuse card placed"),
        StarterUnitTemplate(UnitType.ROOM, "R-201", "Standard Room 201", 150, 2, "Dual flush active"),
        StarterUnitTemplate(UnitType.TABLE, "T-01", "Window Table 1", 22, 4, "Served filtered RO water"),
        StarterUnitTemplate(UnitType.TABLE, "T-02", "Family Booth 2", 35, 6, "Peak dinner booking"),
        StarterUnitTemplate(UnitType.TABLE, "T-03", "Courtyard Table 3", 18, 2, "Qr feedback placard"),
        StarterUnitTemplate(UnitType.ZONE, "Z-KIT", "Main Kitchen & Dishwash", 1450, 120, "Pre-rinse spray check"),
        StarterUnitTemplate(UnitType.ZONE, "Z-LND", "Laundry & Linen Room", 980, 40, "Greywater reuse cycle"),
        StarterUnitTemplate(UnitType.ZONE, "Z-TNK", "Rooftop Tank & Float", 0, 0, "Check float valve daily")
    )

    val checklistTemplates: List<StarterChecklistTemplate> = listOf(
        StarterChecklistTemplate(HotelDept.WATER_UTILITY, "Inspect rooftop tank float valve & overflow line", ChecklistShift.MORNING, "Maintenance"),
        StarterChecklistTemplate(HotelDept.WATER_UTILITY, "Record main water meter & RO TDS reading", ChecklistShift.MORNING, "Supervisor"),
        StarterChecklistTemplate(HotelDept.KITCHEN, "Clean grease trap & strain food scraps before washing", ChecklistShift.MORNING, "Head Chef"),
        StarterChecklistTemplate(HotelDept.SAFETY, "Verify cold-room & freezer temperature logs (FSSAI)", ChecklistShift.MORNING, "Kitchen Lead"),
        StarterChecklistTemplate(HotelDept.HOUSEKEEPING, "Confirm room cistern leak dye check on turnovers", ChecklistShift.EVENING, "Housekeeping"),
        StarterChecklistTemplate(HotelDept.KITCHEN, "Sanitize prep counters, exhaust hood & knife stations", ChecklistShift.EVENING, "Sous Chef"),
        StarterChecklistTemplate(HotelDept.FRONT_DESK, "Update dining table wait times & guest complaints log", ChecklistShift.EVENING, "Floor Manager"),
        StarterChecklistTemplate(HotelDept.WATER_UTILITY, "Shut off non-essential kitchen & garden supply valves", ChecklistShift.CLOSING, "Night Guard"),
        StarterChecklistTemplate(HotelDept.SAFETY, "Check LPG cylinder regulators & main gas valve OFF", ChecklistShift.CLOSING, "Chef Duty"),
        StarterChecklistTemplate(HotelDept.HOUSEKEEPING, "Reconcile linen wash batches & wet/dry waste bins", ChecklistShift.CLOSING, "Housekeeping")
    )

    val quickProblemPresets: List<String> = listOf(
        "Water tanker & municipal bill bahut high aa raha hai",
        "Kitchen grease trap baar-baar block ho raha hai",
        "Peak hours mein restaurant service & order delay ho rahi hai",
        "Hotel rooms mein AC, geyser ya tap leak complaints aa rahi hain",
        "Food waste & ingredient spoilage kam karna hai",
        "Staff shift handoff aur FSSAI hygiene audit maintain karna hai"
    )
}
