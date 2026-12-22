package com.example.ui.qr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.model.HomeTofySection
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.io.FileOutputStream

object QrInviteGenerator {

    private const val SHARE_DIR = "shared_qr"
    private const val SHARE_FILE_NAME = "hometofy_qr_invite.png"

    /**
     * Generates a high-contrast, scannable ISO/IEC 18004 QR code bitmap using ZXing
     * with ErrorCorrectionLevel.H and the HomeTofy robot badge centered cleanly inside.
     */
    fun generateQrBitmap(
        context: Context,
        content: String,
        sizePx: Int = 720,
        accentColorArgb: Int = Color.parseColor("#E53935"),
    ): Bitmap? = runCatching {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8",
        )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val width = matrix.width
        val height = matrix.height

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#101012")
            style = Paint.Style.FILL
        }

        // Measure module size from matrix
        var firstX = -1
        for (x in 0 until width) {
            if (matrix[x, height / 2]) {
                firstX = x
                break
            }
        }
        val safeMargin = if (firstX > 0) firstX else 24

        // Draw crisp dark QR modules
        val step = 1
        for (y in 0 until height step step) {
            var x = 0
            while (x < width) {
                if (matrix[x, y]) {
                    val startX = x
                    while (x < width && matrix[x, y]) x++
                    canvas.drawRect(startX.toFloat(), y.toFloat(), x.toFloat(), (y + 1).toFloat(), darkPaint)
                } else {
                    x++
                }
            }
        }

        // Place rounded HomeTofy robot mascot emblem at center (<= 19% width for reliable scanning)
        val robotBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.img_hometofy_favicon)
        if (robotBitmap != null) {
            val badgeSize = (sizePx * 0.19f).toInt().coerceAtLeast(48)
            val pad = (badgeSize * 0.14f).toInt().coerceAtLeast(6)
            val outerSize = badgeSize + pad * 2
            val cx = width / 2f
            val cy = height / 2f

            val outerRect = RectF(
                cx - outerSize / 2f,
                cy - outerSize / 2f,
                cx + outerSize / 2f,
                cy + outerSize / 2f,
            )
            val outerRadius = outerSize * 0.24f

            // White quiet zone halo behind the center robot
            val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(outerRect, outerRadius, outerRadius, whitePaint)

            // Subtle accent border matching HomeTofy's web color
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = accentColorArgb
                style = Paint.Style.STROKE
                strokeWidth = (sizePx * 0.008f).coerceAtLeast(3f)
            }
            val inset = borderPaint.strokeWidth
            canvas.drawRoundRect(
                RectF(
                    outerRect.left + inset,
                    outerRect.top + inset,
                    outerRect.right - inset,
                    outerRect.bottom - inset,
                ),
                outerRadius * 0.88f,
                outerRadius * 0.88f,
                borderPaint,
            )

            // Clipped rounded robot icon inside
            val iconRect = RectF(
                cx - badgeSize / 2f,
                cy - badgeSize / 2f,
                cx + badgeSize / 2f,
                cy + badgeSize / 2f,
            )
            val iconRadius = badgeSize * 0.2f
            val clipPath = Path().apply {
                addRoundRect(iconRect, iconRadius, iconRadius, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(robotBitmap, null, iconRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            robotBitmap.recycle()
        }

        // Suppress unused warning on safeMargin
        if (safeMargin < 0) return@runCatching null

        bitmap
    }.getOrNull()

    /**
     * Renders a branded, share-ready HomeTofy invite card PNG containing the robot QR code,
     * title, subtitle, and destination link, then opens the Android image share chooser.
     */
    fun shareInviteCardImage(
        context: Context,
        url: String,
        ctaText: String,
        bgArgb: Int,
        surfaceArgb: Int,
        accentArgb: Int,
        textArgb: Int,
    ): Boolean = runCatching {
        val qrBitmap = generateQrBitmap(
            context = context,
            content = url,
            sizePx = 680,
            accentColorArgb = accentArgb,
        ) ?: return false

        val cardWidth = 960
        val cardHeight = 1220
        val card = Bitmap.createBitmap(cardWidth, cardHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)

        // Card outer background
        canvas.drawColor(bgArgb)

        // Inner elevated surface panel
        val panelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = surfaceArgb
            style = Paint.Style.FILL
        }
        val panelRect = RectF(56f, 64f, cardWidth - 56f, cardHeight - 64f)
        canvas.drawRoundRect(panelRect, 56f, 56f, panelPaint)

        // Accent hairline border
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, Color.red(accentArgb), Color.green(accentArgb), Color.blue(accentArgb))
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(panelRect, 56f, 56f, strokePaint)

        // Top robot avatar
        val robotBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.img_hometofy_favicon)
        if (robotBitmap != null) {
            val logoSize = 112f
            val logoRect = RectF(
                (cardWidth - logoSize) / 2f,
                116f,
                (cardWidth + logoSize) / 2f,
                116f + logoSize,
            )
            val clipPath = Path().apply {
                addRoundRect(logoRect, 28f, 28f, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawBitmap(robotBitmap, null, logoRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            robotBitmap.recycle()
        }

        // Brand title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = 62f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("HomeTofy", cardWidth / 2f, 298f, titlePaint)

        // Subtitle CTA
        val ctaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(ctaText, cardWidth / 2f, 348f, ctaPaint)

        // White rounded frame behind QR code
        val qrFrameSize = 620f
        val qrLeft = (cardWidth - qrFrameSize) / 2f
        val qrTop = 392f
        val qrFrameRect = RectF(qrLeft, qrTop, qrLeft + qrFrameSize, qrTop + qrFrameSize)
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(qrFrameRect, 40f, 40f, whitePaint)

        val qrInset = 24f
        val qrDest = RectF(
            qrFrameRect.left + qrInset,
            qrFrameRect.top + qrInset,
            qrFrameRect.right - qrInset,
            qrFrameRect.bottom - qrInset,
        )
        canvas.drawBitmap(qrBitmap, null, qrDest, Paint(Paint.FILTER_BITMAP_FLAG))
        qrBitmap.recycle()

        // Display URL footer
        val urlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val displayUrl = HomeTofySection.formatDisplayPath(url)
        canvas.drawText(displayUrl, cardWidth / 2f, 1084f, urlPaint)

        // Write PNG into cacheDir/shared_qr
        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        val file = File(dir, SHARE_FILE_NAME)
        FileOutputStream(file).use { out ->
            card.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        card.recycle()

        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        val message = context.getString(R.string.qr_share_message, url)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(
            shareIntent,
            context.getString(R.string.qr_share_chooser),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)
}
