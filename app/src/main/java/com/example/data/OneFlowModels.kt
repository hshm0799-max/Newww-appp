package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class OneFlowCategory(val label: String, val shortLabel: String) {
    BILLS("Bills & Receipts", "Bills"),
    TICKETS("Tickets & Travel", "Travel"),
    HEALTH("Health & Rx", "Health"),
    IDEAS("Ideas & Links", "Ideas"),
    CONTACTS("Contacts & Addresses", "Contacts"),
    OTHER("Notes & Other", "Other");

    companion object {
        fun fromRaw(raw: String?): OneFlowCategory =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase(Locale.ROOT) } ?: OTHER
    }
}

enum class OneFlowSourceType(val label: String) {
    PHOTO("Screenshot / Photo"),
    VOICE("Voice Note"),
    LINK("Web Link"),
    TEXT("Quick Note"),
    PDF_NOTE("PDF / Bill Note");

    companion object {
        fun fromRaw(raw: String?): OneFlowSourceType =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase(Locale.ROOT) } ?: TEXT
    }
}

enum class OneFlowReminderUrgency(val label: String) {
    OVERDUE("Overdue"),
    DUE_TODAY("Due Today"),
    UPCOMING("Upcoming"),
    DONE("Completed"),
    NONE("No Date")
}

@Keep
@IgnoreExtraProperties
data class OneFlowItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val rawText: String = "",
    val category: String = OneFlowCategory.OTHER.name,
    val sourceType: String = OneFlowSourceType.TEXT.name,
    val tagsCsv: String = "",
    val dueDateIso: String = "",
    val amountInr: Int = 0,
    val refCode: String = "",
    val sourceUrl: String = "",
    val actionTip: String = "",
    val reminderDone: Boolean = false,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: OneFlowCategory get() = OneFlowCategory.fromRaw(category)
    val sourceEnum: OneFlowSourceType get() = OneFlowSourceType.fromRaw(sourceType)
    val tagsList: List<String>
        get() = tagsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6)
}

data class OneFlowSearchAnswer(
    val query: String,
    val answer: String,
    val matchedIds: List<String>,
    val usedOfflineFallback: Boolean
)

data class OneFlowSnapshot(
    val items: List<OneFlowItem> = emptyList(),
    val isOfflineCache: Boolean = false,
    val lastSyncedLabel: String = "Synced"
)

object OneFlowUtils {
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val URL_REGEX = Regex("https?://[\\w\\-._~:/?#\\[\\]@!$&'()*+,;=%]+", RegexOption.IGNORE_CASE)

    fun isValidIsoDate(raw: String?): Boolean {
        val clean = raw?.trim().orEmpty()
        return clean.isEmpty() || ISO_DATE_REGEX.matches(clean)
    }

    fun normalizeIsoDate(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        return if (ISO_DATE_REGEX.matches(clean)) clean else ""
    }

    fun sanitizeSafeUrl(raw: String?): String {
        val clean = raw?.trim().orEmpty().take(500)
        return if (clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("http://", ignoreCase = true)
        ) {
            clean
        } else {
            ""
        }
    }

    fun extractFirstUrl(text: String): String {
        val match = URL_REGEX.find(text)?.value.orEmpty()
        return sanitizeSafeUrl(match)
    }

    fun reminderUrgency(
        dueDateIso: String,
        reminderDone: Boolean,
        todayIso: String = todayKey()
    ): OneFlowReminderUrgency {
        if (dueDateIso.isBlank() || !ISO_DATE_REGEX.matches(dueDateIso)) {
            return OneFlowReminderUrgency.NONE
        }
        if (reminderDone) return OneFlowReminderUrgency.DONE
        return when {
            dueDateIso < todayIso -> OneFlowReminderUrgency.OVERDUE
            dueDateIso == todayIso -> OneFlowReminderUrgency.DUE_TODAY
            else -> OneFlowReminderUrgency.UPCOMING
        }
    }

    fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /**
     * Fast offline-first keyword & natural-language scorer (supports Hindi/Hinglish synonyms
     * like bijli -> electricity/bill, dawai -> health/rx, train/ticket/pnr -> travel).
     */
    fun searchOffline(items: List<OneFlowItem>, query: String): List<OneFlowItem> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return items
        val tokens = expandQueryTokens(q)
        return items.mapNotNull { item ->
            val haystack = listOf(
                item.title,
                item.summary,
                item.rawText,
                item.tagsCsv,
                item.refCode,
                item.categoryEnum.label,
                item.dueDateIso,
                item.actionTip,
                if (item.amountInr > 0) "${item.amountInr}" else ""
            ).joinToString(" ").lowercase(Locale.ROOT)

            var score = 0
            for (tok in tokens) {
                if (tok in haystack) score += 2
                if (tok in item.title.lowercase(Locale.ROOT)) score += 3
                if (tok in item.refCode.lowercase(Locale.ROOT) && item.refCode.isNotBlank()) score += 4
            }
            if (q in haystack) score += 5
            if (score > 0) item to score else null
        }.sortedWith(
            compareByDescending<Pair<OneFlowItem, Int>> { it.second }
                .thenByDescending { it.first.pinned }
        ).map { it.first }
    }

    private fun expandQueryTokens(query: String): List<String> {
        val rawTokens = query.split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }
        val expanded = mutableSetOf<String>()
        for (tok in rawTokens) {
            expanded += tok
            when (tok) {
                "bijli", "light", "electricity", "power" -> {
                    expanded += listOf("bill", "electricity", "power", "tata", "bijli")
                }
                "dawai", "medicine", "doctor", "parchi", "prescription", "rx" -> {
                    expanded += listOf("health", "medicine", "rx", "doctor", "clinic", "tablet")
                }
                "train", "pnr", "ticket", "flight", "bus", "travel", "ranchi", "patna" -> {
                    expanded += listOf("ticket", "travel", "pnr", "train", "irctc", "flight")
                }
                "bill", "receipt", "invoice", "payment", "due" -> {
                    expanded += listOf("bill", "receipt", "invoice", "due", "paid")
                }
                "link", "reel", "youtube", "video", "idea" -> {
                    expanded += listOf("idea", "link", "http", "video", "reel")
                }
                "address", "phone", "number", "contact", "dost" -> {
                    expanded += listOf("contact", "address", "phone", "mobile")
                }
            }
        }
        return expanded.toList()
    }

    fun buildExportText(items: List<OneFlowItem>): String = buildString {
        appendLine("OneFlow Second Brain Backup")
        appendLine("Exported: ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())}")
        appendLine("Total items: ${items.size}")
        appendLine("====================================")
        items.forEachIndexed { idx, item ->
            appendLine()
            appendLine("${idx + 1}. [${item.categoryEnum.shortLabel}] ${item.title}")
            appendLine("   Summary: ${item.summary}")
            if (item.dueDateIso.isNotBlank()) appendLine("   Due Date: ${item.dueDateIso} (${if (item.reminderDone) "Done" else "Pending"})")
            if (item.amountInr > 0) appendLine("   Amount: Rs ${item.amountInr}")
            if (item.refCode.isNotBlank()) appendLine("   Ref / PNR: ${item.refCode}")
            if (item.tagsCsv.isNotBlank()) appendLine("   Tags: ${item.tagsCsv}")
            if (item.sourceUrl.isNotBlank()) appendLine("   Link: ${item.sourceUrl}")
            if (item.actionTip.isNotBlank()) appendLine("   Action: ${item.actionTip}")
        }
    }
}
