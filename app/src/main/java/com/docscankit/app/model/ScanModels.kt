package com.docscankit.app.model

import android.graphics.Bitmap
import java.io.File

enum class IdCardType(val label: String, val ratioText: String) {
    RESIDENT_ID("주민등록증", "85.6 × 54 mm"),
    DRIVER_LICENSE("운전면허증", "85.6 × 54 mm"),
    BANKBOOK("통장 사본", "계좌번호 가림"),
    RESIDENT_COPY("주민등록등본", "PDF·이미지 가림")
}

enum class CardSide(val label: String) {
    FRONT("앞면"),
    BACK("뒷면")
}

enum class MaskSource(val label: String) {
    LAYOUT_FIXED("카드 레이아웃 고정 영역"),
    OCR_DETECTED("한국어 OCR 자동 감지"),
    USER_MANUAL("사용자 직접 지정")
}

/**
 * 0f..1f 정규화 좌표 기반 가림 영역.
 */
data class NormalizedRect(
    val id: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val source: MaskSource,
    val label: String = "가림 영역"
) {
    fun normalized(): NormalizedRect {
        val l = minOf(left, right).coerceIn(0f, 1f)
        val r = maxOf(left, right).coerceIn(0f, 1f)
        val t = minOf(top, bottom).coerceIn(0f, 1f)
        val b = maxOf(top, bottom).coerceIn(0f, 1f)
        return copy(left = l, top = t, right = r, bottom = b)
    }
}

data class MaskDetectionResult(
    val rects: List<NormalizedRect>,
    val hasConflict: Boolean,
    val conflictMessage: String?,
    val ocrDetectedCount: Int
)

enum class ExportTargetSize(val label: String, val maxBytes: Long?) {
    KB_300("300KB 이하", 300L * 1024L),
    MB_1("1MB 이하", 1024L * 1024L),
    ORIGINAL("원본 화질", null)
}

enum class ExportFormat(val label: String, val mimeType: String, val extension: String) {
    PDF("A4 PDF", "application/pdf", "pdf"),
    JPG("A4 JPG", "image/jpeg", "jpg")
}

enum class ExportColorMode(val label: String) {
    COLOR("컬러 (일반 제출)"),
    FAX_BW("팩스용 흑백 (고대비)")
}

enum class SubmissionPreset(
    val label: String,
    val purposeText: String,
    val targetSize: ExportTargetSize,
    val colorMode: ExportColorMode
) {
    NONE("직접 설정", "본인 확인 제출용", ExportTargetSize.MB_1, ExportColorMode.COLOR),
    JOB("취업용", "취업 서류 제출용", ExportTargetSize.MB_1, ExportColorMode.COLOR),
    LEASE("임대차용", "임대차 계약용", ExportTargetSize.MB_1, ExportColorMode.COLOR),
    LOAN("대출용", "대출 심사용", ExportTargetSize.KB_300, ExportColorMode.COLOR),
    TELECOM("통신용", "통신 가입용", ExportTargetSize.KB_300, ExportColorMode.COLOR),
    FAX("팩스용", "팩스 서류 제출용", ExportTargetSize.MB_1, ExportColorMode.FAX_BW)
}

data class WatermarkConfig(
    val enabled: Boolean = true,
    val recipient: String = "",
    val purpose: String = "본인 확인 제출용",
    val dateText: String = ""
) {
    fun formattedLine(): String {
        val parts = buildList {
            if (recipient.isNotBlank()) add("${recipient.trim()} 제출용")
            if (purpose.isNotBlank()) add(purpose.trim())
            if (dateText.isNotBlank()) add(dateText.trim())
        }
        return parts.joinToString(" · ")
    }
}

enum class ScanStep {
    CAPTURE,
    MASK_EDIT,
    EXPORT_PREPARE
}

data class CapturedCardSide(
    val side: CardSide,
    val bitmap: Bitmap,
    val masks: List<NormalizedRect> = emptyList(),
    val detectionResult: MaskDetectionResult? = null
)

data class ExportResult(
    val file: File,
    val sizeBytes: Long,
    val qualityUsed: Int,
    val format: ExportFormat,
    val pageCount: Int = 1,
    val withinSizeLimit: Boolean = true,
    val verifiedReadable: Boolean = true,
    val hasNoGpsExif: Boolean = true
)

data class SignatureConfig(
    val enabled: Boolean = false,
    val signatureBitmap: Bitmap? = null,
    val stampName: String = ""
)
