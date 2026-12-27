package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.CalendarContract
import android.speech.RecognizerIntent
import android.widget.Toast
import com.example.data.OneFlowItem
import com.example.data.OneFlowUtils
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.max

/**
 * Loads a downscaled bitmap from a Photo Picker URI (max edge 1024px) so multimodal
 * Gemini payloads remain fast and well below the 20MB inline limit.
 */
fun loadScaledBitmapForOneFlow(context: Context, uri: Uri, maxEdge: Int = 1024): Bitmap? =
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val largest = max(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (largest / sample > maxEdge) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }.getOrNull()

fun buildVoiceInputIntent(prompt: String): Intent =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
        putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
    }

fun addReminderToCalendar(context: Context, item: OneFlowItem) {
    runCatching {
        val date = if (item.dueDateIso.isNotBlank()) {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(item.dueDateIso)
        } else {
            null
        }
        val beginMs = (date?.time ?: System.currentTimeMillis()) + 9L * 60 * 60 * 1000
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, "OneFlow: ${item.title}")
            putExtra(
                CalendarContract.Events.DESCRIPTION,
                buildString {
                    appendLine(item.summary)
                    if (item.amountInr > 0) appendLine("Amount: Rs ${item.amountInr}")
                    if (item.refCode.isNotBlank()) appendLine("Ref / PNR: ${item.refCode}")
                    if (item.actionTip.isNotBlank()) appendLine("Tip: ${item.actionTip}")
                }
            )
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMs)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, beginMs + 30L * 60 * 1000)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "No calendar app available on this device.", Toast.LENGTH_SHORT).show()
    }
}

fun openSafeExternalLink(context: Context, rawUrl: String) {
    val safe = OneFlowUtils.sanitizeSafeUrl(rawUrl)
    if (safe.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safe)))
    }.onFailure {
        Toast.makeText(context, "Unable to open link.", Toast.LENGTH_SHORT).show()
    }
}

fun shareOneFlowText(context: Context, title: String, text: String) {
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, title))
    }.onFailure {
        Toast.makeText(context, "Unable to share right now.", Toast.LENGTH_SHORT).show()
    }
}
