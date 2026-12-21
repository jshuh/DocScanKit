package com.docscankit.app.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.docscankit.app.model.NormalizedRect
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 되살릴 수 없는 영구 픽셀 덮어쓰기(마스킹), 2,600px 다운스케일,
 * 그리고 팩스 전송용 로컬 조명 평탄화(그림자/홀로그램 제거) 필터 유틸리티.
 */
object PixelRedactor {

    const val DEFAULT_MAX_EDGE_PX = 2600
    private val REDACT_COLOR = Color.rgb(17, 24, 39)

    // 로컬 배경 밝기 추정을 위한 다운샘플 비율 (원본의 1/16 크기로 저주파 조명 성분 추출)
    private const val BG_ESTIMATE_DIVISOR = 16
    private const val MIN_BG_LUMINANCE = 32f
    private const val TARGET_PAPER_WHITE = 235f
    private const val FAX_CONTRAST_PIVOT = 165f
    private const val FAX_CONTRAST_GAIN = 2.1f

    fun downscaleToMaxEdge(source: Bitmap, maxEdgePx: Int = DEFAULT_MAX_EDGE_PX): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= maxEdgePx) return source
        val scale = maxEdgePx.toFloat() / maxSide.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    /**
     * 원본 비트맵 위에 가림 영역을 직접 픽셀로 덮어써서 복원 불가능한 새 비트맵을 반환한다.
     */
    fun applyPermanentRedaction(source: Bitmap, rects: List<NormalizedRect>): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = REDACT_COLOR
            style = Paint.Style.FILL
        }

        val w = output.width.toFloat()
        val h = output.height.toFloat()
        for (r in rects) {
            val norm = r.normalized()
            val rectF = RectF(norm.left * w, norm.top * h, norm.right * w, norm.bottom * h)
            canvas.drawRect(rectF, paint)
        }
        return output
    }

    /**
     * 팩스 전송용 로컬 조명 평탄화 + 고대비 흑백 변환:
     * 저해상도 배경 밝기 맵으로 그림자·조명 불균일을 먼저 제거한 뒤 대비를 높여
     * 모바일 팩스 수신 시 글자 뭉개짐과 배경 얼룩을 방지한다.
     */
    fun toFaxHighContrastBw(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val bgW = (w / BG_ESTIMATE_DIVISOR).coerceAtLeast(8)
        val bgH = (h / BG_ESTIMATE_DIVISOR).coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(source, bgW, bgH, true)
        val smoothBg = Bitmap.createScaledBitmap(small, w, h, true)
        small.recycle()

        val bgPixels = IntArray(w * h)
        smoothBg.getPixels(bgPixels, 0, w, 0, 0, w, h)
        smoothBg.recycle()

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = 0.299f * r + 0.587f * g + 0.114f * b

            val bc = bgPixels[i]
            val br = (bc shr 16) and 0xFF
            val bg = (bc shr 8) and 0xFF
            val bb = bc and 0xFF
            val bgLum = (0.299f * br + 0.587f * bg + 0.114f * bb).coerceAtLeast(MIN_BG_LUMINANCE)

            // 배경 밝기 정규화 후 팩스용 고대비 적용
            val flattened = ((lum / bgLum) * TARGET_PAPER_WHITE).coerceIn(0f, 255f)
            val stretched = (((flattened - FAX_CONTRAST_PIVOT) * FAX_CONTRAST_GAIN) + FAX_CONTRAST_PIVOT)
                .roundToInt()
                .coerceIn(0, 255)
            pixels[i] = Color.rgb(stretched, stretched, stretched)
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }
}
