package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.OneFlowCategory
import com.example.data.OneFlowItem
import com.example.data.OneFlowSearchAnswer
import com.example.data.OneFlowSourceType
import com.example.data.OneFlowUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class AnalyzedDropResult(
    val title: String,
    val summary: String,
    val extractedText: String,
    val category: OneFlowCategory,
    val tagsCsv: String,
    val dueDateIso: String,
    val amountInr: Int,
    val refCode: String,
    val sourceUrl: String,
    val actionTip: String
)

object OneFlowAiEngine {
    private const val TAG = "OneFlowAiEngine"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private val dropSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string("Short clear title (3-10 words)"),
            "summary" to Schema.string("Concise 1-2 sentence summary in easy English or Hinglish"),
            "extractedText" to Schema.string("Key OCR text, numbers, dates, PNR, consumer ID, medicine names, or address"),
            "category" to Schema.enumeration(
                values = listOf("BILLS", "TICKETS", "HEALTH", "IDEAS", "CONTACTS", "OTHER"),
                description = "Best Smart Vault folder category"
            ),
            "tags" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 short lowercase search tags"
            ),
            "dueDateIso" to Schema.string("Due date, travel date, or follow-up date in YYYY-MM-DD format, or empty string if none"),
            "amountInr" to Schema.integer("Total bill/ticket/payment amount in INR integer, or 0 if none"),
            "refCode" to Schema.string("PNR, invoice number, consumer ID, prescription code, or phone number; empty string if none"),
            "actionTip" to Schema.string("One short smart next-step reminder or action tip")
        )
    )

    private val searchSchema = Schema.obj(
        properties = mapOf(
            "answer" to Schema.string("Direct, helpful answer to the user's question in easy Hinglish/English based strictly on the saved items"),
            "matchedIds" to Schema.array(
                items = Schema.string(),
                description = "IDs of the most relevant saved items from the provided list"
            )
        )
    )

    private fun dropConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = dropSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private fun searchConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = searchSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryDropModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = dropConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackDropModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = dropConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primarySearchModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = searchConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSearchModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = searchConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out; failing over to flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient failure; failing over to flash-lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeMagicDrop(
        rawText: String,
        sourceType: OneFlowSourceType,
        bitmap: Bitmap?
    ): Result<AnalyzedDropResult> = withContext(Dispatchers.IO) {
        try {
            val promptText = buildString {
                appendLine("You are OneFlow, an AI Second Brain organizer for Indian users.")
                appendLine("Today's date is ${OneFlowUtils.todayKey()}.")
                appendLine("Analyze the dropped item (source: ${sourceType.label}) and extract structured vault fields.")
                appendLine("Detect bills, PNR/train/flight tickets, medical prescriptions, useful links/ideas, or contacts/addresses.")
                appendLine("If an image is attached, perform thorough OCR to read amounts, due dates, PNR, names, and phone numbers.")
                appendLine("If a date is visible (even like '10 Jan' or 'due 5th'), output YYYY-MM-DD using the nearest logical year; else empty string.")
                if (rawText.isNotBlank()) {
                    appendLine("User text/note/link: ${rawText.trim().take(1800)}")
                }
            }

            val inputContent = content {
                if (bitmap != null) {
                    image(bitmap)
                }
                text(promptText)
            }

            val jsonStr = runWithFallback(primaryDropModel, fallbackDropModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(inputContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }

            if (jsonStr.isBlank()) {
                return@withContext Result.failure(IllegalStateException("AI returned an empty analysis."))
            }

            val json = JSONObject(jsonStr)
            val tagsArray = json.optJSONArray("tags") ?: JSONArray()
            val tagsCsv = (0 until tagsArray.length())
                .mapNotNull { tagsArray.optString(it).trim().lowercase().takeIf(String::isNotEmpty) }
                .distinct()
                .take(6)
                .joinToString(",")
                .take(240)

            val combinedText = listOf(rawText.trim(), json.optString("extractedText").trim())
                .filter { it.isNotEmpty() }
                .joinToString("\n")
                .take(2000)

            Result.success(
                AnalyzedDropResult(
                    title = json.optString("title", "Saved Note").trim().ifBlank { "Saved Note" }.take(120),
                    summary = json.optString("summary", "Organized in OneFlow Vault.").trim().ifBlank { "Organized in OneFlow Vault." }.take(500),
                    extractedText = combinedText,
                    category = OneFlowCategory.fromRaw(json.optString("category")),
                    tagsCsv = tagsCsv,
                    dueDateIso = OneFlowUtils.normalizeIsoDate(json.optString("dueDateIso")),
                    amountInr = json.optInt("amountInr", 0).coerceIn(0, 10_000_000),
                    refCode = json.optString("refCode", "").trim().take(64),
                    sourceUrl = OneFlowUtils.extractFirstUrl(rawText),
                    actionTip = json.optString("actionTip", "").trim().take(240)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Magic drop analysis timed out", e)
            Result.failure(Exception("AI analysis timed out. You can retry or save as a quick note."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Magic drop analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "AI analysis failed."))
        }
    }

    suspend fun askVault(
        query: String,
        items: List<OneFlowItem>
    ): Result<OneFlowSearchAnswer> = withContext(Dispatchers.IO) {
        try {
            val catalog = items.take(40).joinToString("\n") { item ->
                buildString {
                    append("- ID=${item.id} | [${item.categoryEnum.shortLabel}] ${item.title}")
                    append(" | Summary: ${item.summary}")
                    if (item.dueDateIso.isNotBlank()) append(" | Due: ${item.dueDateIso}")
                    if (item.amountInr > 0) append(" | Amt: Rs ${item.amountInr}")
                    if (item.refCode.isNotBlank()) append(" | Ref: ${item.refCode}")
                    if (item.tagsCsv.isNotBlank()) append(" | Tags: ${item.tagsCsv}")
                }
            }
            val prompt = buildString {
                appendLine("You are OneFlow's Smart Voice Search assistant.")
                appendLine("Answer the user's question directly in friendly Hinglish/English using ONLY the saved vault items below.")
                appendLine("Question: ${query.trim()}")
                appendLine("Saved Vault Items:")
                appendLine(catalog.ifBlank { "(No items saved yet)" })
            }

            val jsonStr = runWithFallback(primarySearchModel, fallbackSearchModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }
            if (jsonStr.isBlank()) {
                return@withContext Result.failure(IllegalStateException("AI returned an empty answer."))
            }
            val json = JSONObject(jsonStr)
            val idsArr = json.optJSONArray("matchedIds") ?: JSONArray()
            val matched = (0 until idsArr.length()).mapNotNull {
                idsArr.optString(it).trim().takeIf(String::isNotEmpty)
            }
            Result.success(
                OneFlowSearchAnswer(
                    query = query.trim(),
                    answer = json.optString("answer", "Found matching vault items below.").trim(),
                    matchedIds = matched,
                    usedOfflineFallback = false
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Vault AI search timed out", e)
            Result.failure(Exception("AI search timed out. Showing instant offline matches."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Vault AI search failed", e)
            Result.failure(Exception(e.localizedMessage ?: "AI search failed. Showing offline matches."))
        }
    }
}
