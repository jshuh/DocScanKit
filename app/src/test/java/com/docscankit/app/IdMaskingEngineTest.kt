package com.docscankit.app

import com.docscankit.app.engine.IdMaskingEngine
import com.docscankit.app.model.ExportColorMode
import com.docscankit.app.model.ExportTargetSize
import com.docscankit.app.model.MaskSource
import com.docscankit.app.model.NormalizedRect
import com.docscankit.app.model.SubmissionPreset
import com.docscankit.app.model.WatermarkConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdMaskingEngineTest {

    @Test
    fun rrnPattern_detectsHyphenAndCompactFormats() {
        assertTrue(IdMaskingEngine.isRrnLine("900101-1234567"))
        assertTrue(IdMaskingEngine.isRrnLine("950512 - 2345678"))
        assertTrue(IdMaskingEngine.isRrnLine("880303~1234567"))
        assertTrue(IdMaskingEngine.isRrnLine("9001011234567"))
    }

    @Test
    fun rrnPattern_ignoresPhoneAndDates() {
        assertFalse(IdMaskingEngine.isRrnLine("010-1234-5678"))
        assertFalse(IdMaskingEngine.isRrnLine("2026.12.20"))
        assertFalse(IdMaskingEngine.isRrnLine("서울특별시 강남구"))
    }

    @Test
    fun driverLicensePattern_detectsStandardFormat() {
        assertTrue(IdMaskingEngine.isDriverLicenseLine("11-22-123456-78"))
        assertTrue(IdMaskingEngine.isDriverLicenseLine("13 - 19 - 012345 - 01"))
        assertFalse(IdMaskingEngine.isDriverLicenseLine("900101-1234567"))
    }

    @Test
    fun iouCrossCheck_flagsConflictWhenBoxesDoNotOverlap() {
        val layoutRrn = NormalizedRect(
            id = "layout",
            left = 0.31f,
            top = 0.42f,
            right = 0.60f,
            bottom = 0.54f,
            source = MaskSource.LAYOUT_FIXED
        )
        val alignedOcr = NormalizedRect(
            id = "ocr1",
            left = 0.34f,
            top = 0.43f,
            right = 0.58f,
            bottom = 0.52f,
            source = MaskSource.OCR_DETECTED
        )
        val misalignedOcr = NormalizedRect(
            id = "ocr2",
            left = 0.05f,
            top = 0.05f,
            right = 0.25f,
            bottom = 0.15f,
            source = MaskSource.OCR_DETECTED
        )

        assertTrue(IdMaskingEngine.hasLayoutOcrOverlap(listOf(alignedOcr), layoutRrn))
        assertFalse(IdMaskingEngine.hasLayoutOcrOverlap(listOf(misalignedOcr), layoutRrn))
    }

    @Test
    fun normalizedRect_clampsAndOrdersCoordinates() {
        val raw = NormalizedRect(
            id = "test",
            left = 0.8f,
            top = 1.2f,
            right = -0.1f,
            bottom = 0.3f,
            source = MaskSource.USER_MANUAL
        ).normalized()

        assertEquals(0.0f, raw.left, 0.0001f)
        assertEquals(0.8f, raw.right, 0.0001f)
        assertEquals(0.3f, raw.top, 0.0001f)
        assertEquals(1.0f, raw.bottom, 0.0001f)
    }

    @Test
    fun watermarkFormattedLine_joinsNonBlankFields() {
        val wm = WatermarkConfig(
            enabled = true,
            recipient = "○○부동산",
            purpose = "임대차 계약용",
            dateText = "2026.12.20"
        )
        assertEquals("○○부동산 제출용 · 임대차 계약용 · 2026.12.20", wm.formattedLine())
    }

    @Test
    fun bankAccountPattern_detectsAccountsAndIgnoresPhoneOrRrn() {
        assertTrue(IdMaskingEngine.isBankAccountLine("110-123-456789"))
        assertTrue(IdMaskingEngine.isBankAccountLine("123456-01-123456"))
        assertTrue(IdMaskingEngine.isBankAccountLine("3561234567890"))
        assertFalse(IdMaskingEngine.isBankAccountLine("010-1234-5678"))
        assertFalse(IdMaskingEngine.isBankAccountLine("900101-1234567"))
        assertFalse(IdMaskingEngine.isBankAccountLine("2026.12.20"))
    }

    @Test
    fun submissionPresets_mapToExpectedTargetSizeAndColorMode() {
        assertEquals(ExportTargetSize.KB_300, SubmissionPreset.LOAN.targetSize)
        assertEquals(ExportTargetSize.KB_300, SubmissionPreset.TELECOM.targetSize)
        assertEquals(ExportColorMode.FAX_BW, SubmissionPreset.FAX.colorMode)
    }

    @Test
    fun residentCopyAndSignatureConfig_supportPdfMaskingAndStamp() {
        assertEquals("주민등록등본", com.docscankit.app.model.IdCardType.RESIDENT_COPY.label)
        val sig = com.docscankit.app.model.SignatureConfig(enabled = true, stampName = "홍길동")
        assertTrue(sig.enabled)
        assertEquals("홍길동", sig.stampName)
    }

    @Test
    fun computeFittedSize_preservesPortraitDocumentAspectRatio() {
        val (w, h) = com.docscankit.app.engine.A4PdfAndCompressor.computeFittedSize(
            srcWidth = 2100,
            srcHeight = 2970,
            maxWidth = 523f,
            maxHeight = 770f
        )
        assertTrue(h > w)
        assertEquals(2100f / 2970f, w / h, 0.01f)
    }

    @Test
    fun freeExportLimit_isSetToOneCompleteTrial() {
        assertEquals(1, com.docscankit.app.data.TrialPrefs.FREE_EXPORT_LIMIT)
    }
}
