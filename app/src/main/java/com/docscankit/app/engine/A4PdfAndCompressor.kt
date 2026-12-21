package com.docscankit.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.exifinterface.media.ExifInterface
import com.docscankit.app.model.CapturedCardSide
import com.docscankit.app.model.ExportColorMode
import com.docscankit.app.model.ExportFormat
import com.docscankit.app.model.ExportResult
import com.docscankit.app.model.ExportTargetSize
import com.docscankit.app.model.IdCardType
import com.docscankit.app.model.SignatureConfig
import com.docscankit.app.model.WatermarkConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * A4(595x842pt) 실제 신분증 크기(85.6x54mm) 배치, 워터마크 합성,
 * 목표 용량(300KB/1MB) 이분 탐색 압축 및 EXIF 메타데이터 제거 내보내기 엔진.
 */
object A4PdfAndCompressor {

    // A4 크기 (72pt/inch 기준: 210x297mm = 595x842pt)
    private const val A4_WIDTH_PT = 595
    private const val A4_HEIGHT_PT = 842

    // 신분증 실제 물리 크기 (85.6 x 54.0 mm) -> pt 변환 (1mm = 72/25.4 pt)
    private const val MM_TO_PT = 72f / 25.4f
    private const val ID_WIDTH_PT = 85.6f * MM_TO_PT   // ~242.65pt
    private const val ID_HEIGHT_PT = 54.0f * MM_TO_PT  // ~153.07pt
    private const val CARD_GAP_PT = 12.0f * MM_TO_PT   // ~34.0pt

    private const val BASE_SCALE_FOR_300_DPI = 3.0f
    private const val DOC_MARGIN_PT = 36f

    internal fun computeFittedSize(
        srcWidth: Int,
        srcHeight: Int,
        maxWidth: Float,
        maxHeight: Float
    ): Pair<Float, Float> {
        if (srcWidth <= 0 || srcHeight <= 0) return maxWidth to maxHeight
        val ratio = minOf(maxWidth / srcWidth.toFloat(), maxHeight / srcHeight.toFloat())
        return (srcWidth * ratio) to (srcHeight * ratio)
    }

    fun export(
        context: Context,
        sides: List<CapturedCardSide>,
        extraPages: List<CapturedCardSide> = emptyList(),
        watermark: WatermarkConfig,
        targetSize: ExportTargetSize,
        format: ExportFormat,
        colorMode: ExportColorMode = ExportColorMode.COLOR,
        signature: SignatureConfig = SignatureConfig(),
        cardType: IdCardType = IdCardType.RESIDENT_ID,
        filenameBase: String
    ): ExportResult {
        fun processSide(side: CapturedCardSide): Pair<com.docscankit.app.model.CardSide, Bitmap> {
            val redacted = PixelRedactor.applyPermanentRedaction(side.bitmap, side.masks)
            val processed = if (colorMode == ExportColorMode.FAX_BW) {
                PixelRedactor.toFaxHighContrastBw(redacted).also { redacted.recycle() }
            } else {
                redacted
            }
            return side.side to processed
        }

        val redactedBitmaps = sides.map(::processSide)
        val redactedExtra = extraPages.map(::processSide)

        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = filenameBase.replace(Regex("""[^a-zA-Z0-9가-힣._-]"""), "_").ifBlank { "id_copy" }
        val outFile = File(exportDir, "${safeName}.${format.extension}")

        val maxBytes = targetSize.maxBytes
        val scales = if (maxBytes == null) listOf(BASE_SCALE_FOR_300_DPI) else listOf(2.5f, 1.8f, 1.3f, 1.0f)

        var bestBytes: ByteArray? = null
        var bestQuality = 90

        try {
            for (scale in scales) {
                if (maxBytes == null) {
                    val bytes = renderA4Bytes(redactedBitmaps, redactedExtra, watermark, signature, cardType, format, scale, quality = 92)
                    bestBytes = bytes
                    bestQuality = 92
                    break
                }

                // 이분 탐색으로 목표 용량 이하 최대 JPEG 품질 탐색
                var low = 18
                var high = 92
                var foundUnderLimit: ByteArray? = null
                var foundQuality = low

                while (low <= high) {
                    val mid = (low + high) / 2
                    val candidate = renderA4Bytes(redactedBitmaps, redactedExtra, watermark, signature, cardType, format, scale, mid)
                    if (candidate.size <= maxBytes) {
                        foundUnderLimit = candidate
                        foundQuality = mid
                        low = mid + 1
                    } else {
                        high = mid - 1
                    }
                }

                if (foundUnderLimit != null) {
                    bestBytes = foundUnderLimit
                    bestQuality = foundQuality
                    break
                } else if (scale == scales.last()) {
                    bestBytes = renderA4Bytes(redactedBitmaps, redactedExtra, watermark, signature, cardType, format, scale, low)
                    bestQuality = low
                }
            }
        } finally {
            redactedBitmaps.forEach { it.second.recycle() }
            redactedExtra.forEach { it.second.recycle() }
        }

        val finalBytes = bestBytes ?: ByteArray(0)
        FileOutputStream(outFile).use { fos ->
            fos.write(finalBytes)
        }

        val (verifiedPages, readable, noGps) = verifyOutputFile(outFile, format)
        val sizeOk = maxBytes == null || outFile.length() <= maxBytes

        return ExportResult(
            file = outFile,
            sizeBytes = outFile.length(),
            qualityUsed = bestQuality,
            format = format,
            pageCount = verifiedPages,
            withinSizeLimit = sizeOk,
            verifiedReadable = readable,
            hasNoGpsExif = noGps
        )
    }

    private fun verifyOutputFile(file: File, format: ExportFormat): Triple<Int, Boolean, Boolean> {
        if (!file.exists() || file.length() == 0L) return Triple(0, false, false)
        return try {
            if (format == ExportFormat.JPG) {
                val exif = ExifInterface(file)
                val hasGps = exif.latLong != null
                Triple(1, true, !hasGps)
            } else {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val count = renderer.pageCount
                        Triple(count, count > 0, true)
                    }
                }
            }
        } catch (_: Throwable) {
            Triple(0, false, false)
        }
    }

    /**
     * 3단계 화면에서 실제 가림·팩스 보정·워터마크·도장 결과를 즉시 확인할 수 있는 A4 미리보기 비트맵 생성.
     */
    fun renderPreviewBitmap(
        sides: List<CapturedCardSide>,
        watermark: WatermarkConfig,
        signature: SignatureConfig,
        cardType: IdCardType,
        colorMode: ExportColorMode,
        renderScale: Float = 1.0f
    ): Bitmap {
        val redactedBitmaps = sides.map { side ->
            val redacted = PixelRedactor.applyPermanentRedaction(side.bitmap, side.masks)
            val processed = if (colorMode == ExportColorMode.FAX_BW) {
                PixelRedactor.toFaxHighContrastBw(redacted).also { redacted.recycle() }
            } else {
                redacted
            }
            side.side to processed
        }
        val pageW = (A4_WIDTH_PT * renderScale).roundToInt()
        val pageH = (A4_HEIGHT_PT * renderScale).roundToInt()
        val a4Bitmap = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(a4Bitmap)
            canvas.drawColor(Color.WHITE)
            drawA4Content(canvas, redactedBitmaps, watermark, signature, cardType, renderScale)
        } finally {
            redactedBitmaps.forEach { it.second.recycle() }
        }
        return a4Bitmap
    }

    private fun renderA4Bytes(
        redactedSides: List<Pair<com.docscankit.app.model.CardSide, Bitmap>>,
        redactedExtra: List<Pair<com.docscankit.app.model.CardSide, Bitmap>>,
        watermark: WatermarkConfig,
        signature: SignatureConfig,
        cardType: IdCardType,
        format: ExportFormat,
        renderScale: Float,
        quality: Int
    ): ByteArray {
        val pageW = (A4_WIDTH_PT * renderScale).roundToInt()
        val pageH = (A4_HEIGHT_PT * renderScale).roundToInt()

        fun renderSinglePage(
            pageSides: List<Pair<com.docscankit.app.model.CardSide, Bitmap>>,
            pageCardType: IdCardType
        ): ByteArray {
            val a4Bitmap = Bitmap.createBitmap(pageW, pageH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(a4Bitmap)
            canvas.drawColor(Color.WHITE)
            drawA4Content(canvas, pageSides, watermark, signature, pageCardType, renderScale)
            return ByteArrayOutputStream().use { bos ->
                a4Bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bos)
                a4Bitmap.recycle()
                bos.toByteArray()
            }
        }

        val firstPageBytes = renderSinglePage(redactedSides, cardType)
        if (format == ExportFormat.JPG) {
            return firstPageBytes
        }

        val pdf = PdfDocument()
        val allPagesBytes = buildList {
            add(firstPageBytes)
            for (extra in redactedExtra) {
                add(renderSinglePage(listOf(extra), IdCardType.RESIDENT_COPY))
            }
        }

        allPagesBytes.forEachIndexed { idx, jpgBytes ->
            val decoded = android.graphics.BitmapFactory.decodeByteArray(jpgBytes, 0, jpgBytes.size)
            val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, idx + 1).create()
            val page = pdf.startPage(pageInfo)
            page.canvas.drawBitmap(
                decoded,
                null,
                RectF(0f, 0f, A4_WIDTH_PT.toFloat(), A4_HEIGHT_PT.toFloat()),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            pdf.finishPage(page)
            decoded.recycle()
        }

        return ByteArrayOutputStream().use { bos ->
            pdf.writeTo(bos)
            pdf.close()
            bos.toByteArray()
        }
    }

    private fun drawA4Content(
        canvas: Canvas,
        redactedSides: List<Pair<com.docscankit.app.model.CardSide, Bitmap>>,
        watermark: WatermarkConfig,
        signature: SignatureConfig,
        cardType: IdCardType,
        scale: Float
    ) {
        val pageW = A4_WIDTH_PT * scale
        val pageH = A4_HEIGHT_PT * scale
        val gap = CARD_GAP_PT * scale

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(180, 186, 196)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * scale
            pathEffect = DashPathEffect(floatArrayOf(6f * scale, 4f * scale), 0f)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(107, 114, 128)
            textSize = 9.5f * scale
            typeface = Typeface.DEFAULT_BOLD
        }
        val imgPaint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

        val isFixedIdCard = cardType == IdCardType.RESIDENT_ID || cardType == IdCardType.DRIVER_LICENSE
        if (isFixedIdCard) {
            val cardW = ID_WIDTH_PT * scale
            val cardH = ID_HEIGHT_PT * scale
            val totalHeight = redactedSides.size * cardH + (redactedSides.size - 1).coerceAtLeast(0) * gap
            var currentTop = (pageH - totalHeight) / 2f
            val left = (pageW - cardW) / 2f

            for ((side, bmp) in redactedSides) {
                canvas.drawText("${side.label} (실제 크기 85.6×54mm)", left, currentTop - 6f * scale, labelPaint)
                val dest = RectF(left, currentTop, left + cardW, currentTop + cardH)
                canvas.drawBitmap(bmp, null, dest, imgPaint)
                canvas.drawRect(dest, borderPaint)
                currentTop += cardH + gap
            }
        } else {
            val margin = DOC_MARGIN_PT * scale
            val maxSlotW = pageW - margin * 2f
            val count = redactedSides.size.coerceAtLeast(1)
            val maxSlotH = (pageH - margin * 2f - gap * (count - 1)) / count
            val fittedRects = redactedSides.map { (_, bmp) ->
                computeFittedSize(bmp.width, bmp.height, maxSlotW, maxSlotH)
            }
            val totalHeight = fittedRects.sumOf { it.second.toDouble() }.toFloat() + gap * (count - 1)
            var currentTop = (pageH - totalHeight) / 2f

            redactedSides.forEachIndexed { idx, (_, bmp) ->
                val (drawW, drawH) = fittedRects[idx]
                val left = (pageW - drawW) / 2f
                val dest = RectF(left, currentTop, left + drawW, currentTop + drawH)
                canvas.drawBitmap(bmp, null, dest, imgPaint)
                canvas.drawRect(dest, borderPaint)
                currentTop += drawH + gap
            }
        }

        if (watermark.enabled) {
            val wmText = watermark.formattedLine()
            if (wmText.isNotBlank()) {
                val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(72, 30, 64, 175)
                    textSize = 16f * scale
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                canvas.save()
                canvas.rotate(-24f, pageW / 2f, pageH / 2f)
                canvas.drawText(wmText, pageW / 2f, pageH * 0.40f, wmPaint)
                canvas.drawText(wmText, pageW / 2f, pageH * 0.62f, wmPaint)
                canvas.restore()

                val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(140, 55, 65, 81)
                    textSize = 9f * scale
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(wmText, pageW / 2f, pageH - 28f * scale, footerPaint)
            }
        }

        if (signature.enabled) {
            val sigRight = pageW - 44f * scale
            val sigBottom = pageH - 52f * scale
            signature.signatureBitmap?.let { sigBmp ->
                val sigW = 90f * scale
                val sigH = 44f * scale
                val dest = RectF(sigRight - sigW, sigBottom - sigH, sigRight, sigBottom)
                canvas.drawBitmap(sigBmp, null, dest, imgPaint)
            }
            if (signature.stampName.isNotBlank()) {
                val stampSize = 36f * scale
                val stampRect = RectF(sigRight - stampSize, sigBottom - stampSize, sigRight, sigBottom)
                val stampPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(220, 38, 38)
                    style = Paint.Style.STROKE
                    strokeWidth = 2f * scale
                }
                val stampTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(220, 38, 38)
                    textSize = 11f * scale
                    typeface = Typeface.DEFAULT_BOLD
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawRoundRect(stampRect, 6f * scale, 6f * scale, stampPaint)
                canvas.drawText(
                    signature.stampName.take(3),
                    stampRect.centerX(),
                    stampRect.centerY() + 4f * scale,
                    stampTextPaint
                )
            }
        }
    }
}
