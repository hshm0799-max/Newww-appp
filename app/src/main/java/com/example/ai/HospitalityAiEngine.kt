package com.example.ai

import android.util.Log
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

data class GeneratedHospitalityPlan(
    val problemSummary: String,
    val rootCause: String,
    val urgency: String,
    val monthlySavingsInr: Int,
    val waterImpactLiters: Int,
    val immediateSteps: String,
    val staffSop: String,
    val preventionTips: String
)

object HospitalityAiEngine {
    private const val TAG = "HospitalityAiEngine"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable", "overloaded", "high demand", "resource exhausted",
        "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
    )

    private val planSchema = Schema.obj(
        properties = mapOf(
            "problemSummary" to Schema.string("Concise 5-12 word title of the hotel/restaurant problem"),
            "rootCause" to Schema.string("Most likely root cause in 1-2 clear sentences"),
            "urgency" to Schema.string("Urgency level: LOW, MEDIUM, HIGH, or CRITICAL"),
            "monthlySavingsInr" to Schema.integer("Realistic estimated monthly cost savings in Indian Rupees (INR)"),
            "waterImpactLiters" to Schema.integer("Estimated monthly water liters saved or protected (0 if not water related)"),
            "immediateSteps" to Schema.array(
                items = Schema.string(),
                description = "4 concrete action steps to solve this problem today"
            ),
            "staffSop" to Schema.array(
                items = Schema.string(),
                description = "3-4 daily staff SOP checklist rules to assign per shift"
            ),
            "preventionTips" to Schema.array(
                items = Schema.string(),
                description = "3 long-term prevention tips tailored to Indian hotels/restaurants"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = planSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    suspend fun solveHospitalityProblem(
        problemDescription: String,
        propertyContext: String,
        language: String
    ): Result<GeneratedHospitalityPlan> = withContext(Dispatchers.IO) {
        val prompt = buildString {
            appendLine("You are an expert Indian hotel, restaurant, FSSAI hygiene, kitchen operations, and water conservation consultant.")
            appendLine("Respond in clear, practical $language (if Hinglish, use easy Roman-script Hindi + English business terms).")
            appendLine("Property context: $propertyContext")
            appendLine("Problem reported by owner/manager: ${problemDescription.trim()}")
            appendLine("Give realistic Indian INR cost savings, practical shift-level SOPs, and water/utility impact.")
        }

        val input = content { text(prompt) }

        val rawJson = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { streamText(primaryModel, input) }
        } catch (t: Throwable) {
            currentCoroutineContext().ensureActive()
            if (isFallbackEligible(t)) {
                Log.w(TAG, "Primary model failed (${t.javaClass.simpleName}), trying fallback")
                try {
                    withTimeout(FALLBACK_TIMEOUT_MS) { streamText(fallbackModel, input) }
                } catch (fallbackErr: Throwable) {
                    currentCoroutineContext().ensureActive()
                    return@withContext Result.failure(Exception(friendlyError(fallbackErr), fallbackErr))
                }
            } else {
                return@withContext Result.failure(Exception(friendlyError(t), t))
            }
        }

        runCatching { parsePlan(rawJson) }.onFailure { err ->
            Log.w(TAG, "Failed to parse AI plan JSON", err)
        }
    }

    private suspend fun streamText(
        model: GenerativeModel,
        input: com.google.firebase.ai.type.Content
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            chunk.text?.let { sb.append(it) }
        }
        return sb.toString().trim()
    }

    private fun parsePlan(raw: String): GeneratedHospitalityPlan {
        val clean = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val obj = JSONObject(clean)
        fun bullets(key: String): String {
            val value = obj.opt(key)
            return when (value) {
                is JSONArray -> buildString {
                    for (i in 0 until value.length()) {
                        val line = value.optString(i).trim()
                        if (line.isNotEmpty()) {
                            if (isNotEmpty()) append('\n')
                            append("• ").append(line)
                        }
                    }
                }
                else -> obj.optString(key).trim()
            }
        }
        val urgencyRaw = obj.optString("urgency", "MEDIUM").uppercase()
        val urgency = if (urgencyRaw in listOf("LOW", "MEDIUM", "HIGH", "CRITICAL")) urgencyRaw else "MEDIUM"
        return GeneratedHospitalityPlan(
            problemSummary = obj.optString("problemSummary", "Hotel Action Plan").trim(),
            rootCause = obj.optString("rootCause", "").trim(),
            urgency = urgency,
            monthlySavingsInr = obj.optInt("monthlySavingsInr", 0).coerceIn(0, 10_000_000),
            waterImpactLiters = obj.optInt("waterImpactLiters", 0).coerceIn(0, 1_000_000),
            immediateSteps = bullets("immediateSteps"),
            staffSop = bullets("staffSop"),
            preventionTips = bullets("preventionTips")
        )
    }

    private fun isFallbackEligible(error: Throwable): Boolean {
        if (error is TimeoutCancellationException || error is RequestTimeoutException) return true
        if (error is QuotaExceededException || error is ServerException) return true
        val msg = error.message.orEmpty().lowercase()
        if (NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
        if (TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return true
        if (TRANSIENT_PHRASES.any { msg.contains(it) }) return true
        return error.cause != null && error !is CancellationException && isFallbackEligible(error.cause!!)
    }

    private fun friendlyError(error: Throwable): String {
        val msg = error.message.orEmpty()
        return when {
            error is TimeoutCancellationException || error is RequestTimeoutException ->
                "AI response took too long. Please retry on a stronger connection."
            error is QuotaExceededException ->
                "AI is busy right now. Please try again in a minute."
            msg.contains("403") || msg.contains("App Check", ignoreCase = true) ->
                "App verification is still initializing. Please try again in a moment."
            else -> "Could not generate plan right now. Please try again."
        }
    }
}
