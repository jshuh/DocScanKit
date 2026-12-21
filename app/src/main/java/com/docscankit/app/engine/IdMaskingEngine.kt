package com.docscankit.app.engine

import android.graphics.Bitmap
import android.graphics.Rect
import com.docscankit.app.model.CardSide
import com.docscankit.app.model.IdCardType
import com.docscankit.app.model.MaskDetectionResult
import com.docscankit.app.model.MaskSource
import com.docscankit.app.model.NormalizedRect
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min

/**
 * 신분증 자동 가림 엔진:
 * 1) 카드 규격(85.6x54mm) 기반 고정 영역
 * 2) ML Kit 한국어 OCR 주민등록번호(6자리-7자리) 패턴 감지
 * 두 결과를 교차 검증하여 불일치 시 사용자 확인을 요청한다.
 */
class IdMaskingEngine {

    private val recognizer = TextRecognition.getClient(
        KoreanTextRecognizerOptions.Builder().build()
    )

    companion object {
        private val RRN_HYPHEN_REGEX = Regex("""(\d{6})\s*[-–—~.]\s*(\d{7})""")
        private val RRN_COMPACT_REGEX = Regex("""\b(\d{2})(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])([1-8]\d{6})\b""")
        private val LICENSE_NUM_REGEX = Regex("""\d{2}\s*[-–—]\s*\d{2}\s*[-–—]\s*\d{6}\s*[-–—]\s*\d{2}""")
        private val BANK_ACCOUNT_REGEX = Regex("""\b\d{2,6}\s*[-–—.\s]\s*\d{2,6}\s*[-–—.\s]\s*\d{2,6}(?:\s*[-–—.\s]\s*\d{1,4})?\b""")
        private val BANK_ACCOUNT_COMPACT_REGEX = Regex("""\b\d{10,14}\b""")
        private const val OVERLAP_IOU_THRESHOLD = 0.25f
        private const val OCR_BOX_PADDING_X = 0.015f
        private const val OCR_BOX_PADDING_Y = 0.012f

        internal fun isRrnLine(text: String): Boolean =
            RRN_HYPHEN_REGEX.containsMatchIn(text) || RRN_COMPACT_REGEX.containsMatchIn(text)

        internal fun isDriverLicenseLine(text: String): Boolean =
            LICENSE_NUM_REGEX.containsMatchIn(text)

        internal fun isBankAccountLine(text: String): Boolean {
            if (isRrnLine(text) || isDriverLicenseLine(text)) return false
            // 전화번호(010/02/031 등) 및 날짜(2026.12.20) 오탐 방지
            if (Regex("""^(01[016789]|02|0[3-6][1-5])\s*[-–—.]\s*\d{3,4}\s*[-–—.]\s*\d{4}$""").matches(text.trim())) {
                return false
            }
            if (Regex("""^\d{4}\s*[./-]\s*\d{1,2}\s*[./-]\s*\d{1,2}$""").matches(text.trim())) {
                return false
            }
            return BANK_ACCOUNT_REGEX.containsMatchIn(text) || BANK_ACCOUNT_COMPACT_REGEX.containsMatchIn(text)
        }

        internal fun computeIou(a: NormalizedRect, b: NormalizedRect): Float {
            val interLeft = max(a.left, b.left)
            val interTop = max(a.top, b.top)
            val interRight = min(a.right, b.right)
            val interBottom = min(a.bottom, b.bottom)
            val interArea = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
            if (interArea <= 0f) return 0f
            val areaA = (a.right - a.left) * (a.bottom - a.top)
            val areaB = (b.right - b.left) * (b.bottom - b.top)
            val union = areaA + areaB - interArea
            return if (union > 0f) interArea / union else 0f
        }

        internal fun hasLayoutOcrOverlap(
            ocrRects: List<NormalizedRect>,
            layoutRrn: NormalizedRect?
        ): Boolean = layoutRrn != null && ocrRects.any { computeIou(it, layoutRrn) >= OVERLAP_IOU_THRESHOLD }
    }

    suspend fun detectMasks(
        bitmap: Bitmap,
        cardType: IdCardType,
        side: CardSide
    ): MaskDetectionResult {
        val layoutRects = fixedLayoutRects(cardType, side)

        val ocrText = runKoreanOcr(bitmap)
        val ocrRects = if (ocrText != null) {
            extractSensitiveRectsFromOcr(ocrText, bitmap.width, bitmap.height, cardType)
        } else {
            emptyList()
        }

        if (side == CardSide.BACK) {
            return MaskDetectionResult(
                rects = ocrRects,
                hasConflict = false,
                conflictMessage = if (ocrRects.isNotEmpty()) "뒷면에서도 숫자 패턴 ${ocrRects.size}건을 감지해 가렸습니다." else null,
                ocrDetectedCount = ocrRects.size
            )
        }

        if (ocrRects.isEmpty()) {
            return MaskDetectionResult(
                rects = layoutRects,
                hasConflict = true,
                conflictMessage = "빛 반사나 홀로그램으로 숫자가 자동 인식되지 않았습니다. 카드 규격 기준 영역을 확인하거나 손가락으로 가림 영역을 조정하세요.",
                ocrDetectedCount = 0
            )
        }

        val layoutRrn = layoutRects.firstOrNull()
        val hasOverlap = if (cardType == IdCardType.RESIDENT_COPY) {
            true
        } else {
            hasLayoutOcrOverlap(ocrRects, layoutRrn)
        }

        val merged = buildList {
            addAll(ocrRects)
            if (!hasOverlap) {
                addAll(layoutRects)
            } else {
                // 운전면허증의 경우 면허번호 고정 영역 등 RRN 외 영역 유지
                layoutRects.drop(1).forEach { extra ->
                    if (ocrRects.none { computeIou(it, extra) >= OVERLAP_IOU_THRESHOLD }) {
                        add(extra)
                    }
                }
            }
        }

        val conflictMsg = if (!hasOverlap) {
            "OCR 감지 위치와 카드 규격 기준 위치가 다릅니다. 두 영역을 모두 표시했으니 내보내기 전에 확인해 주세요."
        } else {
            null
        }

        return MaskDetectionResult(
            rects = merged,
            hasConflict = !hasOverlap,
            conflictMessage = conflictMsg,
            ocrDetectedCount = ocrRects.size
        )
    }

    private fun fixedLayoutRects(cardType: IdCardType, side: CardSide): List<NormalizedRect> {
        if (side == CardSide.BACK) {
            // 뒷면 주소 변경란 / 지문 등 필요 시 사용자가 추가할 수 있도록 빈 목록 반환
            return emptyList()
        }
        return when (cardType) {
            IdCardType.RESIDENT_ID -> listOf(
                NormalizedRect(
                    id = "layout_rrn_back",
                    left = 0.31f,
                    top = 0.42f,
                    right = 0.60f,
                    bottom = 0.54f,
                    source = MaskSource.LAYOUT_FIXED,
                    label = "주민번호 뒷자리 (규격)"
                )
            )
            IdCardType.DRIVER_LICENSE -> listOf(
                NormalizedRect(
                    id = "layout_dl_rrn_back",
                    left = 0.34f,
                    top = 0.40f,
                    right = 0.63f,
                    bottom = 0.52f,
                    source = MaskSource.LAYOUT_FIXED,
                    label = "주민번호 뒷자리 (규격)"
                ),
                NormalizedRect(
                    id = "layout_dl_number",
                    left = 0.27f,
                    top = 0.23f,
                    right = 0.75f,
                    bottom = 0.34f,
                    source = MaskSource.LAYOUT_FIXED,
                    label = "면허번호 (규격)"
                )
            )
            IdCardType.BANKBOOK -> listOf(
                NormalizedRect(
                    id = "layout_bank_account",
                    left = 0.22f,
                    top = 0.36f,
                    right = 0.78f,
                    bottom = 0.48f,
                    source = MaskSource.LAYOUT_FIXED,
                    label = "계좌번호 (규격 추정)"
                )
            )
            IdCardType.RESIDENT_COPY -> emptyList()
        }
    }

    private suspend fun runKoreanOcr(bitmap: Bitmap): Text? =
        suspendCancellableCoroutine { cont ->
            val image = InputImage.fromBitmap(bitmap, 0)
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(null)
                }
        }

    private fun extractSensitiveRectsFromOcr(
        text: Text,
        imgWidth: Int,
        imgHeight: Int,
        cardType: IdCardType
    ): List<NormalizedRect> {
        if (imgWidth <= 0 || imgHeight <= 0) return emptyList()
        val found = mutableListOf<NormalizedRect>()

        for (block in text.textBlocks) {
            for (line in block.lines) {
                val lineText = line.text
                val box = line.boundingBox ?: continue

                if (isRrnLine(lineText)) {
                    val backDigitsBox = findBackSevenDigitsBox(line, box)
                    found.add(toNormalizedRect(backDigitsBox, imgWidth, imgHeight, "주민번호 뒷자리 (OCR)"))
                } else if (isDriverLicenseLine(lineText)) {
                    found.add(toNormalizedRect(box, imgWidth, imgHeight, "면허번호 (OCR)"))
                } else if (cardType == IdCardType.BANKBOOK && isBankAccountLine(lineText)) {
                    // 통장 사본: 계좌번호 뒤쪽 60% 가림
                    val maskedLeft = box.left + (box.width() * 0.35f).toInt()
                    val acctBox = Rect(maskedLeft, box.top, box.right, box.bottom)
                    found.add(toNormalizedRect(acctBox, imgWidth, imgHeight, "계좌번호 (OCR)"))
                }
            }
        }
        return found
    }

    private fun findBackSevenDigitsBox(line: Text.Line, fallbackLineBox: Rect): Rect {
        val elements = line.elements
        val sevenDigitElem = elements.firstOrNull { elem ->
            val digitsOnly = elem.text.filter { it.isDigit() }
            digitsOnly.length == 7
        }
        if (sevenDigitElem?.boundingBox != null) {
            return sevenDigitElem.boundingBox!!
        }
        // 한 덩어리로 인식된 경우 오른쪽 절반(뒷자리 7자리 영역) 추정
        val halfLeft = fallbackLineBox.left + (fallbackLineBox.width() * 0.46f).toInt()
        return Rect(halfLeft, fallbackLineBox.top, fallbackLineBox.right, fallbackLineBox.bottom)
    }

    private fun toNormalizedRect(
        rect: Rect,
        imgWidth: Int,
        imgHeight: Int,
        label: String
    ): NormalizedRect {
        val l = (rect.left.toFloat() / imgWidth - OCR_BOX_PADDING_X).coerceIn(0f, 1f)
        val t = (rect.top.toFloat() / imgHeight - OCR_BOX_PADDING_Y).coerceIn(0f, 1f)
        val r = (rect.right.toFloat() / imgWidth + OCR_BOX_PADDING_X).coerceIn(0f, 1f)
        val b = (rect.bottom.toFloat() / imgHeight + OCR_BOX_PADDING_Y).coerceIn(0f, 1f)
        return NormalizedRect(
            id = "ocr_${UUID.randomUUID()}",
            left = l,
            top = t,
            right = r,
            bottom = b,
            source = MaskSource.OCR_DETECTED,
            label = label
        )
    }

    private fun iou(a: NormalizedRect, b: NormalizedRect): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        val interArea = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
        if (interArea <= 0f) return 0f
        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)
        val union = areaA + areaB - interArea
        return if (union > 0f) interArea / union else 0f
    }
}
