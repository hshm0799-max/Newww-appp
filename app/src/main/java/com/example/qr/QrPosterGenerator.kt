package com.example.qr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.data.DietaryType
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

object QrPosterGenerator {

    fun formatShareableMenuText(
        restaurantName: String,
        tableLabel: String,
        items: List<MenuItem>,
        maxLength: Int = 1800
    ): String {
        val available = items.filter { it.isAvailable }
        val sb = StringBuilder()
        sb.appendLine(restaurantName.ifBlank { "JalRaksha Eco Restaurant" })
        if (tableLabel.isNotBlank() && tableLabel != "All Tables") {
            sb.appendLine("Table: $tableLabel")
        }
        sb.appendLine("Digital Menu (INR):")
        val grouped = available.groupBy { MenuCategory.fromRaw(it.category) }
        for ((cat, list) in grouped) {
            val section = buildString {
                appendLine()
                appendLine("[${cat.label}]")
                list.forEach { item ->
                    val tag = if (DietaryType.fromRaw(item.dietary).isVeg) "V" else "NV"
                    val star = if (item.isBestseller) "*" else ""
                    appendLine("- ${item.name}$star ($tag) Rs.${item.priceInr}")
                }
            }
            if (sb.length + section.length > maxLength) {
                sb.appendLine("\n...ask staff for full menu.")
                break
            }
            sb.append(section)
        }
        return sb.toString().trim()
    }

    fun generateQrBitmap(content: String, sizePx: Int = 640): Bitmap? {
        val safeContent = content.trim().ifBlank { "Digital Menu" }
        return runCatching {
            val hints = mapOf(
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to 2
            )
            val matrix = QRCodeWriter().encode(
                safeContent,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val width = matrix.width
            val height = matrix.height
            val pixels = IntArray(width * height)
            val darkColor = Color.rgb(11, 59, 70) // DeepSlateTeal for crisp scan contrast
            val lightColor = Color.WHITE
            for (y in 0 until height) {
                val offset = y * width
                for (x in 0 until width) {
                    pixels[offset + x] = if (matrix.get(x, y)) darkColor else lightColor
                }
            }
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, width, 0, 0, width, height)
            }
        }.getOrNull()
    }

    fun renderTablePosterBitmap(
        restaurantName: String,
        tableLabel: String,
        subtitle: String,
        qrBitmap: Bitmap
    ): Bitmap {
        val width = 1080
        val height = 1440
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(11, 59, 70) }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Inner white card
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawRoundRect(RectF(68f, 92f, width - 68f, height - 92f), 48f, 48f, cardPaint)

        // Top emerald bar
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(30, 142, 104) }
        canvas.drawRoundRect(RectF(140f, 150f, width - 140f, 224f), 36f, 36f, accentPaint)

        val pillText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SCAN TO VIEW DIGITAL MENU", width / 2f, 199f, pillText)

        // Restaurant title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(11, 59, 70)
            textSize = 58f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cleanName = restaurantName.ifBlank { "Eco Restaurant" }.take(28)
        canvas.drawText(cleanName, width / 2f, 326f, titlePaint)

        // Table label badge
        val tablePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 119, 145)
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val displayTable = if (tableLabel.isBlank() || tableLabel == "All Tables") "ALL TABLES" else "TABLE $tableLabel"
        canvas.drawText(displayTable, width / 2f, 392f, tablePaint)

        // QR Frame & Bitmap
        val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(228, 244, 246)
        }
        canvas.drawRoundRect(RectF(180f, 448f, width - 180f, 1168f), 36f, 36f, framePaint)
        val qrRect = RectF(216f, 484f, width - 216f, 1132f)
        canvas.drawBitmap(qrBitmap, null, qrRect, Paint(Paint.FILTER_BITMAP_FLAG))

        // Footer hint
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(79, 107, 114)
            textSize = 32f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(subtitle.take(44), width / 2f, 1236f, footerPaint)

        val ecoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 142, 104)
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Paperless • Eco-Friendly Dining • JalRaksha", width / 2f, 1296f, ecoPaint)

        return bmp
    }

    fun sharePosterPng(
        context: Context,
        posterBitmap: Bitmap,
        restaurantName: String,
        tableLabel: String
    ): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "qr_posters").apply { mkdirs() }
        val safeFileTag = tableLabel.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "menu" }
        val file = File(dir, "qr_menu_$safeFileTag.png")
        FileOutputStream(file).use { out ->
            posterBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "$restaurantName - Digital QR Menu ($tableLabel)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share / Print QR Menu Poster"))
    }
}
