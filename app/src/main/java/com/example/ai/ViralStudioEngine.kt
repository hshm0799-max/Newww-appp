package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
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
import kotlin.math.max

data class VideoMetadataSummary(
    val uri: Uri,
    val displayName: String,
    val durationSec: Int,
    val width: Int,
    val height: Int,
    val isVertical: Boolean,
    val previewFrames: List<Bitmap>
)

data class GeneratedViralKit(
    val viralTopic: String,
    val viralScore: Int,
    val contentSummary: String,
    val ytTitle: String,
    val ytAltTitle: String,
    val ytHook: String,
    val ytDescription: String,
    val ytHashtags: String,
    val ytBestTime: String,
    val ytStrategy: String,
    val igHook: String,
    val igCaption: String,
    val igHashtags: String,
    val igCoverTip: String,
    val igBestTime: String,
    val igStrategy: String,
    val fbHeadline: String,
    val fbPost: String,
    val fbHashtags: String,
    val fbBestTime: String,
    val fbStrategy: String,
    val growthChecklist: String
)

object ViralStudioEngine {
    private const val TAG = "ViralStudioEngine"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded"
    )

    private val viralKitSchema = Schema.obj(
        properties = mapOf(
            "viralTopic" to Schema.string("Core viral angle/topic in 5-10 words"),
            "viralScore" to Schema.integer("Estimated viral potential score from 40 to 99"),
            "contentSummary" to Schema.string("Concise 1-2 sentence summary of what appears in the video"),
            "ytTitle" to Schema.string("High-CTR YouTube Shorts/Video SEO title under 75 characters"),
            "ytAltTitle" to Schema.string("Strong A/B test alternate YouTube title"),
            "ytHook" to Schema.string("First 3-second spoken/text hook for YouTube retention"),
            "ytDescription" to Schema.string("SEO-rich YouTube description with keywords and CTA"),
            "ytHashtags" to Schema.string("Space-separated YouTube hashtags (10-12 tags)"),
            "ytBestTime" to Schema.string("Best posting window in IST for Indian YouTube audience"),
            "ytStrategy" to Schema.string("Actionable YouTube Shorts/Video reach & retention strategy"),
            "igHook" to Schema.string("Scroll-stopping Instagram Reels opening hook"),
            "igCaption" to Schema.string("Engaging Instagram Reels caption with question CTA"),
            "igHashtags" to Schema.string("Space-separated trending & niche Instagram hashtags (15 tags)"),
            "igCoverTip" to Schema.string("Exact cover frame and on-screen text suggestion"),
            "igBestTime" to Schema.string("Best posting window in IST for Instagram Reels"),
            "igStrategy" to Schema.string("Instagram algorithm strategy for shares, saves, and replay loops"),
            "fbHeadline" to Schema.string("Catchy share-worthy headline for Facebook Page/Reels"),
            "fbPost" to Schema.string("Conversational Facebook Page post copy driving comments and shares"),
            "fbHashtags" to Schema.string("Space-separated Facebook hashtags (6-10 tags)"),
            "fbBestTime" to Schema.string("Best posting window in IST for Facebook Page"),
            "fbStrategy" to Schema.string("Facebook reach strategy focusing on shares and groups"),
            "growthChecklist" to Schema.array(
                items = Schema.string(),
                description = "4 concise pre-upload checklist tips for maximum cross-platform reach"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = viralKitSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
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

    suspend fun extractVideoSummary(
        context: Context,
        uri: Uri,
        displayName: String
    ): VideoMetadataSummary = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        var durationSec = 0
        var width = 0
        var height = 0
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            durationSec = (durationMs / 1000L).toInt().coerceAtLeast(0)
            width = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0

            val samplePointsUs = if (durationMs > 1500L) {
                listOf(
                    (durationMs * 0.12).toLong() * 1000L,
                    (durationMs * 0.48).toLong() * 1000L,
                    (durationMs * 0.82).toLong() * 1000L
                )
            } else {
                listOf(0L)
            }

            samplePointsUs.forEach { timeUs ->
                val rawFrame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (rawFrame != null) {
                    val scaled = scaleDown(rawFrame, maxDim = 640)
                    if (scaled !== rawFrame) rawFrame.recycle()
                    frames.add(scaled)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to extract video frames/metadata", e)
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        VideoMetadataSummary(
            uri = uri,
            displayName = displayName.ifBlank { "Selected Video" },
            durationSec = durationSec,
            width = width,
            height = height,
            isVertical = height >= width && height > 0,
            previewFrames = frames
        )
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim || largest <= 0) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeAndGenerateKit(
        video: VideoMetadataSummary?,
        topicHint: String,
        language: String,
        goal: String
    ): GeneratedViralKit {
        val formatInfo = if (video != null) {
            val orient = if (video.isVertical) "vertical 9:16 (ideal for Shorts/Reels)" else "landscape 16:9 (ideal for long-form YouTube/FB)"
            "Video file: ${video.displayName}, duration: ${video.durationSec}s, resolution: ${video.width}x${video.height} ($orient)."
        } else {
            "No video frames attached; analyze strictly based on the creator's topic brief."
        }

        val prompt = content {
            video?.previewFrames?.forEach { frame ->
                image(frame)
            }
            text(
                """
                You are an expert Indian social media growth strategist specializing in YouTube Shorts/Videos, Instagram Reels, and Facebook Pages for Indian audiences.
                Inspect the attached video frames (if provided) and creator brief below, then produce a complete high-reach viral launch kit.
                $formatInfo
                Creator topic / notes: ${topicHint.ifBlank { "Analyze visually from frames" }}
                Preferred language/style: $language
                Primary goal: $goal

                Requirements:
                - Make titles, hooks, captions, and hashtags genuinely specific to what you see in the frames and the brief (avoid generic filler).
                - Use natural, punchy $language copy tailored for Indian viewers.
                - Include high-intent SEO keywords for YouTube, share/save triggers for Instagram Reels, and community discussion hooks for Facebook Pages.
                - Provide realistic Indian Standard Time (IST) posting windows.
                - Return strictly valid JSON matching the provided schema.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                chunk.text?.let { buffer.append(it) }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI model returned an empty response. Please try again.")
        }

        return parseViralKitJson(jsonText)
    }

    private fun parseViralKitJson(rawJson: String): GeneratedViralKit {
        val obj = JSONObject(rawJson)
        val checklistArray = obj.optJSONArray("growthChecklist") ?: JSONArray()
        val checklistJoined = buildString {
            for (i in 0 until checklistArray.length()) {
                val item = checklistArray.optString(i).trim()
                if (item.isNotEmpty()) {
                    if (isNotEmpty()) append("\n")
                    append("• ")
                    append(item)
                }
            }
        }
        return GeneratedViralKit(
            viralTopic = obj.optString("viralTopic", "Trending Video Topic").take(120),
            viralScore = obj.optInt("viralScore", 75).coerceIn(1, 100),
            contentSummary = obj.optString("contentSummary").take(320),
            ytTitle = obj.optString("ytTitle").take(120),
            ytAltTitle = obj.optString("ytAltTitle").take(120),
            ytHook = obj.optString("ytHook").take(260),
            ytDescription = obj.optString("ytDescription").take(1200),
            ytHashtags = obj.optString("ytHashtags").take(350),
            ytBestTime = obj.optString("ytBestTime").take(100),
            ytStrategy = obj.optString("ytStrategy").take(600),
            igHook = obj.optString("igHook").take(260),
            igCaption = obj.optString("igCaption").take(1000),
            igHashtags = obj.optString("igHashtags").take(450),
            igCoverTip = obj.optString("igCoverTip").take(260),
            igBestTime = obj.optString("igBestTime").take(100),
            igStrategy = obj.optString("igStrategy").take(600),
            fbHeadline = obj.optString("fbHeadline").take(160),
            fbPost = obj.optString("fbPost").take(1000),
            fbHashtags = obj.optString("fbHashtags").take(300),
            fbBestTime = obj.optString("fbBestTime").take(100),
            fbStrategy = obj.optString("fbStrategy").take(600),
            growthChecklist = checklistJoined.take(700)
        )
    }
}
