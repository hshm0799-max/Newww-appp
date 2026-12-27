package com.example.security

import java.net.URI
import java.util.Locale

sealed class ValidationResult {
    data class Valid(val sanitized: String) : ValidationResult()
    data class Invalid(val reason: String) : ValidationResult()
}

/**
 * Centralized input sanitization, safe URL checks, and anti-spam throttling
 * aligned 1:1 with Firestore security rule invariants.
 */
object SecurityGuard {

    private val CONTROL_CHARS_MULTI = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")
    private val CONTROL_CHARS_SINGLE = Regex("[\\u0000-\\u001F\\u007F]")
    private val MULTI_WHITESPACE = Regex("\\s+")
    private val VALID_DOC_ID = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
    private val SCRIPT_TAG = Regex("<\\s*/?\\s*script[^>]*>", RegexOption.IGNORE_CASE)

    fun sanitizeSingleLine(raw: String, maxLen: Int): String =
        raw
            .replace(SCRIPT_TAG, "")
            .replace(CONTROL_CHARS_SINGLE, " ")
            .replace(MULTI_WHITESPACE, " ")
            .trim()
            .take(maxLen.coerceAtLeast(0))

    fun sanitizeMultiLine(raw: String, maxLen: Int): String =
        raw
            .replace(SCRIPT_TAG, "")
            .replace(CONTROL_CHARS_MULTI, "")
            .trim()
            .take(maxLen.coerceAtLeast(0))

    fun isValidFirestoreId(id: String): Boolean = VALID_DOC_ID.matches(id)

    fun validateVideoTitle(raw: String): ValidationResult {
        val clean = sanitizeSingleLine(raw, 120)
        return when {
            clean.length < 3 -> ValidationResult.Invalid("Title must be at least 3 characters.")
            clean.length > 120 -> ValidationResult.Invalid("Title cannot exceed 120 characters.")
            else -> ValidationResult.Valid(clean)
        }
    }

    fun validateCommentText(raw: String): ValidationResult {
        val clean = sanitizeMultiLine(raw, 500)
        return when {
            clean.isEmpty() -> ValidationResult.Invalid("Write a comment before posting.")
            clean.length > 500 -> ValidationResult.Invalid("Comment cannot exceed 500 characters.")
            else -> ValidationResult.Valid(clean)
        }
    }

    fun validatePlaylistTitle(raw: String): ValidationResult {
        val clean = sanitizeSingleLine(raw, 60)
        return when {
            clean.isEmpty() -> ValidationResult.Invalid("Enter a playlist name.")
            else -> ValidationResult.Valid(clean)
        }
    }

    fun sanitizeSearchQuery(raw: String): String =
        sanitizeSingleLine(raw, 80)

    /**
     * Allows only http/https URLs pointing to public hosts (blocks javascript:,
     * data:, file:, intent:, loopback, and private network ranges).
     */
    fun isSafeExternalUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            if (scheme != "http" && scheme != "https") return false
            val host = uri.host?.lowercase(Locale.US) ?: return false
            if (host.isBlank() || host == "localhost" || host == "0.0.0.0" || host == "::1") return false
            if (host.startsWith("127.") || host.startsWith("10.") || host.startsWith("192.168.") ||
                host.startsWith("169.254.") || isPrivate172(host)
            ) return false
            if (host.endsWith(".local") || host.endsWith(".internal")) return false
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun isPrivate172(host: String): Boolean {
        if (!host.startsWith("172.")) return false
        val parts = host.split(".")
        val second = parts.getOrNull(1)?.toIntOrNull() ?: return false
        return second in 16..31
    }
}

/**
 * Thread-safe sliding-window rate limiter protecting UI mutations from
 * accidental double-taps and rapid automated spam bursts.
 */
class ActionRateLimiter(
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val timestamps = HashMap<String, ArrayDeque<Long>>()

    @Synchronized
    fun allow(actionKey: String, maxActions: Int, windowMs: Long): Boolean {
        val now = clockMs()
        val safeMax = maxActions.coerceAtLeast(1)
        val safeWindow = windowMs.coerceAtLeast(1L)
        val queue = timestamps.getOrPut(actionKey) { ArrayDeque() }
        while (queue.isNotEmpty() && now - queue.first() >= safeWindow) {
            queue.removeFirst()
        }
        return if (queue.size < safeMax) {
            queue.addLast(now)
            true
        } else {
            false
        }
    }

    @Synchronized
    fun remainingCooldownSec(actionKey: String, windowMs: Long): Int {
        val now = clockMs()
        val queue = timestamps[actionKey] ?: return 0
        if (queue.isEmpty()) return 0
        val waitMs = (windowMs - (now - queue.first())).coerceAtLeast(0L)
        return ((waitMs + 999L) / 1000L).toInt()
    }
}
