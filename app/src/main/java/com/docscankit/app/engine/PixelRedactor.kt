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
 * 되살릴 수 없는 영구 픽셀 덮어쓰기(마스킹) 및 2,600px 다운스케일 유틸리티.
 */
object PixelRedactor {

    const val DEFAULT_MAX_EDGE_PX = 2600
    private val REDACT_COLOR = Color.rgb(17, 24, 39)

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
     * 팩스 전송용 고대비 흑백 변환: 회색 배경 노이즈를 줄이고 문자/경계선을 선명하게 만든다.
     */
    fun toFaxHighContrastBw(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val lum = (0.299f * r + 0.587f * g + 0.114f * b)
            // 고대비 S-커브/클리핑으로 팩스 가독성 향상 (밝은 배경은 흰색, 어두운 글자는 진하게)
            val stretched = (((lum - 128f) * 1.65f) + 138f).roundToInt().coerceIn(0, 255)
            pixels[i] = Color.rgb(stretched, stretched, stretched)
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(pixels, 0, w, 0, 0, w, h)
        }
    }
}
