package com.docscankit.app.ui

import android.app.Application
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.docscankit.app.billing.BillingManager
import com.docscankit.app.data.TrialPrefs
import com.docscankit.app.engine.A4PdfAndCompressor
import com.docscankit.app.engine.IdMaskingEngine
import com.docscankit.app.engine.PixelRedactor
import com.docscankit.app.model.CapturedCardSide
import com.docscankit.app.model.CardSide
import com.docscankit.app.model.ExportColorMode
import com.docscankit.app.model.ExportFormat
import com.docscankit.app.model.ExportResult
import com.docscankit.app.model.ExportTargetSize
import com.docscankit.app.model.IdCardType
import com.docscankit.app.model.MaskSource
import com.docscankit.app.model.NormalizedRect
import com.docscankit.app.model.ScanStep
import com.docscankit.app.model.SignatureConfig
import com.docscankit.app.model.SubmissionPreset
import com.docscankit.app.model.WatermarkConfig
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class ScanUiState(
    val step: ScanStep = ScanStep.CAPTURE,
    val cardType: IdCardType = IdCardType.RESIDENT_ID,
    val activeSide: CardSide = CardSide.FRONT,
    val frontCard: CapturedCardSide? = null,
    val backCard: CapturedCardSide? = null,
    val extraBundlePages: List<CapturedCardSide> = emptyList(),
    val selectedMaskId: String? = null,
    val conflictConfirmed: Boolean = false,
    val hasExportedCurrentSession: Boolean = false,
    val isDetecting: Boolean = false,
    val isExporting: Boolean = false,
    val watermark: WatermarkConfig = WatermarkConfig(
        enabled = true,
        recipient = "",
        purpose = "본인 확인 제출용",
        dateText = SimpleDateFormat("yyyy.M.d", Locale.KOREA).format(Date())
    ),
    val targetSize: ExportTargetSize = ExportTargetSize.MB_1,
    val exportFormat: ExportFormat = ExportFormat.PDF,
    val colorMode: ExportColorMode = ExportColorMode.COLOR,
    val selectedPreset: SubmissionPreset = SubmissionPreset.NONE,
    val signature: SignatureConfig = SignatureConfig(),
    val a4PreviewBitmap: Bitmap? = null,
    val showWipeAfterSharePrompt: Boolean = false,
    val exportResult: ExportResult? = null,
    val freeRemaining: Int = TrialPrefs.FREE_EXPORT_LIMIT,
    val isLifetimeUnlocked: Boolean = false,
    val showPaywall: Boolean = false,
    val billingMessage: String? = null,
    val scannerModuleReady: Boolean = true,
    val statusMessage: String? = null
)

class ScanViewModel(application: Application) : AndroidViewModel(application) {

    private val trialPrefs = TrialPrefs(application)
    private var activeDetectionJob: Job? = null
    private var activeExportJob: Job? = null
    private val maskingEngine = IdMaskingEngine()
    val billingManager: BillingManager = BillingManager(application) { unlocked ->
        trialPrefs.setLifetimeUnlocked(unlocked)
        if (!unlocked) {
            _uiState.update { it.copy(isLifetimeUnlocked = false) }
            return@BillingManager
        }
        billingManager.clearMessage()
        _uiState.update {
            it.copy(
                isLifetimeUnlocked = true,
                showPaywall = false,
                billingMessage = null,
                statusMessage = "평생 이용권이 활성화되었습니다."
            )
        }
    }

    private val _uiState = MutableStateFlow(
        ScanUiState(
            freeRemaining = trialPrefs.getFreeRemaining(),
            isLifetimeUnlocked = trialPrefs.isLifetimeUnlocked(),
            watermark = WatermarkConfig(
                enabled = true,
                recipient = trialPrefs.getLastRecipient(),
                purpose = "본인 확인 제출용",
                dateText = SimpleDateFormat("yyyy.M.d", Locale.KOREA).format(Date())
            ),
            signature = SignatureConfig(
                enabled = trialPrefs.getLastStampName().isNotBlank(),
                stampName = trialPrefs.getLastStampName()
            )
        )
    )
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    init {
        preinstallScannerModule()
        viewModelScope.launch {
            billingManager.billingMessage.collect { message ->
                if (message != null) {
                    _uiState.update { state ->
                        if (state.showPaywall) {
                            state.copy(billingMessage = message)
                        } else {
                            state.copy(statusMessage = message)
                        }
                    }
                    billingManager.clearMessage()
                }
            }
        }
    }

    private fun preinstallScannerModule() {
        val ctx = getApplication<Application>()
        val scanner = GmsDocumentScanning.getClient(
            GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(2)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
        )
        val moduleInstallClient = ModuleInstall.getClient(ctx)
        moduleInstallClient.areModulesAvailable(scanner)
            .addOnSuccessListener { response ->
                if (!response.areModulesAvailable()) {
                    _uiState.update { it.copy(scannerModuleReady = false) }
                    val request = ModuleInstallRequest.newBuilder().addApi(scanner).build()
                    moduleInstallClient.installModules(request)
                        .addOnSuccessListener {
                            _uiState.update { it.copy(scannerModuleReady = true) }
                        }
                }
            }
    }

    fun setCardType(type: IdCardType) {
        _uiState.update { it.copy(cardType = type) }
    }

    fun setStep(step: ScanStep) {
        val currentState = _uiState.value
        if (currentState.isDetecting || currentState.isExporting) return
        _uiState.update { it.copy(step = step, selectedMaskId = null) }
        if (step == ScanStep.EXPORT_PREPARE) {
            refreshA4Preview()
        }
    }

    fun setActiveSide(side: CardSide) {
        _uiState.update { it.copy(activeSide = side, selectedMaskId = null) }
    }

    fun onScanUrisReceived(uris: List<Uri>, targetSide: CardSide?) {
        if (uris.isEmpty()) return
        val currentState = _uiState.value
        if (currentState.isDetecting || currentState.isExporting) return
        _uiState.update { it.copy(isDetecting = true, statusMessage = null) }
        activeDetectionJob = viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val cardType = _uiState.value.cardType

                val decoded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        decodeNormalizedBitmap(ctx, uri)
                    }
                }

                if (decoded.isEmpty()) {
                    _uiState.update {
                        it.copy(statusMessage = "이미지를 불러오지 못했습니다.")
                    }
                    return@launch
                }

                if (targetSide != null) {
                    val bmp = decoded.first()
                    val detection = maskingEngine.detectMasks(bmp, cardType, targetSide)
                    val sideData = CapturedCardSide(
                        side = targetSide,
                        bitmap = bmp,
                        masks = detection.rects,
                        detectionResult = detection
                    )
                    _uiState.update { state ->
                        if (targetSide == CardSide.FRONT) {
                            state.copy(frontCard = sideData, activeSide = CardSide.FRONT)
                        } else {
                            state.copy(backCard = sideData, activeSide = CardSide.BACK)
                        }
                    }
                } else {
                    // 한 번에 1~2장 스캔 시 앞면 -> 뒷면 순서로 배정
                    val frontBmp = decoded[0]
                    val frontDet = maskingEngine.detectMasks(frontBmp, cardType, CardSide.FRONT)
                    val frontData = CapturedCardSide(CardSide.FRONT, frontBmp, frontDet.rects, frontDet)

                    val backData = if (decoded.size >= 2) {
                        val backBmp = decoded[1]
                        val backDet = maskingEngine.detectMasks(backBmp, cardType, CardSide.BACK)
                        CapturedCardSide(CardSide.BACK, backBmp, backDet.rects, backDet)
                    } else {
                        _uiState.value.backCard
                    }

                    _uiState.update {
                        it.copy(
                            frontCard = frontData,
                            backCard = backData,
                            activeSide = CardSide.FRONT,
                            step = ScanStep.MASK_EDIT
                        )
                    }
                }

                _uiState.update { state ->
                    val nextStep = if (state.frontCard != null) ScanStep.MASK_EDIT else state.step
                    state.copy(step = nextStep)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        statusMessage = "이미지 처리 중 오류가 발생했습니다: ${t.localizedMessage ?: "알 수 없는 오류"}"
                    )
                }
            } finally {
                _uiState.update { it.copy(isDetecting = false) }
            }
        }
    }

    /**
     * URI에서 EXIF 회전·반전 정보를 읽어 정규 방향의 다운스케일 비트맵으로 디코딩한다.
     */
    private fun decodeNormalizedBitmap(ctx: Application, uri: Uri): Bitmap? {
        val orientation = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { exifStream ->
                ExifInterface(exifStream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        var downscaled: Bitmap? = null
        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { boundsStream ->
                BitmapFactory.decodeStream(boundsStream, null, boundsOptions)
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    boundsOptions.outWidth,
                    boundsOptions.outHeight,
                    PixelRedactor.DEFAULT_MAX_EDGE_PX
                )
            }

            val decoded = ctx.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            downscaled = PixelRedactor.downscaleToMaxEdge(decoded)
            if (downscaled !== decoded) {
                decoded.recycle()
            }

            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.setRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.setRotate(270f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
                else -> return downscaled
            }

            val oriented = Bitmap.createBitmap(
                downscaled,
                0,
                0,
                downscaled.width,
                downscaled.height,
                matrix,
                true
            )
            if (oriented !== downscaled) {
                downscaled.recycle()
            }
            oriented
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            downscaled?.let { if (!it.isRecycled) it.recycle() }
            null
        }
    }

    /**
     * 목표 최대 변([maxEdgePx]) 이상을 유지하는 2의 거듭제곱 기반 inSampleSize를 계산한다.
     */
    private fun calculateInSampleSize(width: Int, height: Int, maxEdgePx: Int): Int {
        if (width <= 0 || height <= 0 || maxEdgePx <= 0) return 1
        val maxSide = maxOf(width, height)
        var inSampleSize = 1
        while (maxSide / (inSampleSize * 2) >= maxEdgePx) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    fun selectMask(maskId: String?) {
        _uiState.update { it.copy(selectedMaskId = maskId) }
    }

    fun addManualMask(rect: NormalizedRect) {
        val norm = rect.normalized()
        if ((norm.right - norm.left) < 0.03f || (norm.bottom - norm.top) < 0.02f) return
        val newMask = norm.copy(
            id = "manual_${UUID.randomUUID()}",
            source = MaskSource.USER_MANUAL,
            label = "직접 가림"
        )
        updateCurrentSideMasks { it + newMask }
        _uiState.update { it.copy(selectedMaskId = newMask.id) }
    }

    fun deleteMask(maskId: String) {
        updateCurrentSideMasks { list -> list.filterNot { it.id == maskId } }
        _uiState.update { state ->
            if (state.selectedMaskId == maskId) state.copy(selectedMaskId = null) else state
        }
    }

    fun resetMasksToAuto() {
        val side = _uiState.value.activeSide
        val current = if (side == CardSide.FRONT) _uiState.value.frontCard else _uiState.value.backCard
        val defaultRects = current?.detectionResult?.rects ?: return
        updateCurrentSideMasks { defaultRects }
        _uiState.update { it.copy(selectedMaskId = null) }
    }

    private fun updateCurrentSideMasks(transform: (List<NormalizedRect>) -> List<NormalizedRect>) {
        _uiState.update { state ->
            when (state.activeSide) {
                CardSide.FRONT -> {
                    val front = state.frontCard ?: return@update state
                    state.copy(frontCard = front.copy(masks = transform(front.masks)))
                }
                CardSide.BACK -> {
                    val back = state.backCard ?: return@update state
                    state.copy(backCard = back.copy(masks = transform(back.masks)))
                }
            }
        }
    }

    fun updateWatermark(transform: (WatermarkConfig) -> WatermarkConfig) {
        _uiState.update {
            val updated = transform(it.watermark)
            trialPrefs.saveLastRecipient(updated.recipient)
            it.copy(watermark = updated)
        }
        if (_uiState.value.step == ScanStep.EXPORT_PREPARE) refreshA4Preview()
    }

    fun updateSignature(transform: (SignatureConfig) -> SignatureConfig) {
        _uiState.update {
            val updated = transform(it.signature)
            trialPrefs.saveLastStampName(updated.stampName)
            it.copy(signature = updated)
        }
        if (_uiState.value.step == ScanStep.EXPORT_PREPARE) refreshA4Preview()
    }

    fun onPdfUriReceived(uri: Uri) {
        val currentState = _uiState.value
        if (currentState.isDetecting || currentState.isExporting) return
        _uiState.update {
            it.copy(
                isDetecting = true,
                cardType = IdCardType.RESIDENT_COPY,
                statusMessage = null
            )
        }
        activeDetectionJob = viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                var totalPdfPages = 0
                val pages = withContext(Dispatchers.IO) {
                    val rendered = mutableListOf<Bitmap>()
                    ctx.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            totalPdfPages = renderer.pageCount
                            val count = renderer.pageCount.coerceAtMost(10)
                            for (i in 0 until count) {
                                renderer.openPage(i).use { page ->
                                    val scale = (1800f / page.width.coerceAtLeast(1)).coerceIn(1.5f, 3.0f)
                                    val w = (page.width * scale).toInt()
                                    val h = (page.height * scale).toInt()
                                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                    Canvas(bmp).drawColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    val scaled = PixelRedactor.downscaleToMaxEdge(bmp, 2600)
                                    if (scaled !== bmp) bmp.recycle()
                                    rendered.add(scaled)
                                }
                            }
                        }
                    }
                    rendered
                }

                if (pages.isEmpty()) {
                    _uiState.update { it.copy(statusMessage = "PDF 페이지를 열지 못했습니다.") }
                    return@launch
                }

                val frontDet = maskingEngine.detectMasks(pages[0], IdCardType.RESIDENT_COPY, CardSide.FRONT)
                val frontData = CapturedCardSide(CardSide.FRONT, pages[0], frontDet.rects, frontDet)
                val backData = if (pages.size >= 2) {
                    val backDet = maskingEngine.detectMasks(pages[1], IdCardType.RESIDENT_COPY, CardSide.FRONT)
                    CapturedCardSide(CardSide.BACK, pages[1], backDet.rects, backDet)
                } else {
                    null
                }
                val extraData = if (pages.size > 2) {
                    pages.drop(2).map { bmp ->
                        val det = maskingEngine.detectMasks(bmp, IdCardType.RESIDENT_COPY, CardSide.FRONT)
                        CapturedCardSide(CardSide.FRONT, bmp, det.rects, det)
                    }
                } else {
                    emptyList()
                }
                val pageNote = if (totalPdfPages > 10) " (전체 ${totalPdfPages}쪽 중 10쪽까지 불러옴)" else ""

                _uiState.update {
                    it.copy(
                        frontCard = frontData,
                        backCard = backData,
                        extraBundlePages = extraData,
                        activeSide = CardSide.FRONT,
                        step = ScanStep.MASK_EDIT,
                        statusMessage = "PDF ${pages.size}페이지에서 주민번호 뒷자리를 자동 감지했습니다.$pageNote"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                _uiState.update {
                    it.copy(statusMessage = "암호가 설정되었거나 접근 권한이 없는 PDF 파일입니다.")
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        statusMessage = "PDF 파일을 여는 중 오류가 발생했습니다: ${t.localizedMessage ?: "파일 형식을 확인해 주세요."}"
                    )
                }
            } finally {
                _uiState.update { it.copy(isDetecting = false) }
            }
        }
    }

    fun setTargetSize(size: ExportTargetSize) {
        _uiState.update { it.copy(targetSize = size) }
    }

    fun setExportFormat(format: ExportFormat) {
        _uiState.update { it.copy(exportFormat = format) }
    }

    fun setColorMode(mode: ExportColorMode) {
        _uiState.update { it.copy(colorMode = mode) }
        if (_uiState.value.step == ScanStep.EXPORT_PREPARE) refreshA4Preview()
    }

    fun refreshA4Preview() {
        val state = _uiState.value
        val sides = buildList {
            state.frontCard?.let { add(it) }
            state.backCard?.let { add(it) }
        }
        if (sides.isEmpty()) return
        viewModelScope.launch {
            val preview = withContext(Dispatchers.Default) {
                A4PdfAndCompressor.renderPreviewBitmap(
                    sides = sides,
                    watermark = state.watermark,
                    signature = state.signature,
                    cardType = state.cardType,
                    colorMode = state.colorMode,
                    renderScale = 1.0f
                )
            }
            _uiState.update { it.copy(a4PreviewBitmap = preview) }
        }
    }

    fun onShareReturned() {
        if (_uiState.value.frontCard != null) {
            _uiState.update { it.copy(showWipeAfterSharePrompt = true) }
        }
    }

    fun dismissWipeAfterSharePrompt() {
        _uiState.update { it.copy(showWipeAfterSharePrompt = false) }
    }

    fun confirmConflict() {
        _uiState.update { it.copy(conflictConfirmed = true) }
    }

    fun addBundlePagesFromUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val currentState = _uiState.value
        if (currentState.isDetecting || currentState.isExporting) return
        _uiState.update { it.copy(isDetecting = true, statusMessage = null) }
        activeDetectionJob = viewModelScope.launch {
            try {
                val ctx = getApplication<Application>()
                val added = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        decodeNormalizedBitmap(ctx, uri)?.let { bmp ->
                            val det = maskingEngine.detectMasks(bmp, IdCardType.RESIDENT_COPY, CardSide.FRONT)
                            CapturedCardSide(CardSide.FRONT, bmp, det.rects, det)
                        }
                    }
                }
                ensureActive()
                if (added.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            extraBundlePages = it.extraBundlePages + added,
                            exportFormat = ExportFormat.PDF,
                            statusMessage = "서류 묶음에 ${added.size}페이지가 추가되었습니다."
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update { it.copy(statusMessage = "서류 페이지 추가 중 오류: ${t.localizedMessage ?: "알 수 없음"}") }
            } finally {
                _uiState.update { it.copy(isDetecting = false) }
            }
        }
    }

    fun saveToDownloads() {
        generateExport(forceFaxPreset = false) { res ->
            viewModelScope.launch {
                val saved = withContext(Dispatchers.IO) {
                    val ctx = getApplication<Application>()
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val values = ContentValues().apply {
                                put(MediaStore.Downloads.DISPLAY_NAME, res.file.name)
                                put(MediaStore.Downloads.MIME_TYPE, res.format.mimeType)
                                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                            }
                            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            if (uri != null) {
                                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                                    res.file.inputStream().use { inp -> inp.copyTo(out) }
                                }
                                true
                            } else false
                        } else {
                            false
                        }
                    } catch (_: Throwable) {
                        false
                    }
                }
                _uiState.update {
                    it.copy(
                        statusMessage = if (saved) {
                            "다운로드 폴더에 저장되었습니다: ${res.file.name}"
                        } else {
                            "저장 실패: 공유 버튼으로 파일 앱에 저장해 주세요."
                        }
                    )
                }
            }
        }
    }

    fun applyPreset(preset: SubmissionPreset) {
        _uiState.update { state ->
            state.copy(
                selectedPreset = preset,
                targetSize = preset.targetSize,
                colorMode = preset.colorMode,
                watermark = state.watermark.copy(enabled = true, purpose = preset.purposeText),
                statusMessage = "${preset.label} 프리셋 적용 (${preset.targetSize.label} · ${preset.purposeText})"
            )
        }
    }

    fun generateExport(
        forceFaxPreset: Boolean = false,
        onReadyToShare: (ExportResult) -> Unit
    ) {
        val state = _uiState.value
        if (state.isExporting || state.isDetecting) return
        if (!state.hasExportedCurrentSession && !trialPrefs.canExport()) {
            _uiState.update { it.copy(showPaywall = true) }
            return
        }
        val sides = buildList {
            state.frontCard?.let { add(it) }
            state.backCard?.let { add(it) }
        }
        if (sides.isEmpty()) return

        val effectiveFormat = if (forceFaxPreset) ExportFormat.PDF else state.exportFormat
        val effectiveColor = if (forceFaxPreset) ExportColorMode.FAX_BW else state.colorMode

        _uiState.update { it.copy(isExporting = true, statusMessage = null) }
        activeExportJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val dateTag = SimpleDateFormat("yyyyMMdd", Locale.KOREA).format(Date())
                    val prefix = if (state.watermark.recipient.isNotBlank()) {
                        "신분증사본_${state.watermark.recipient.trim()}_$dateTag"
                    } else {
                        "신분증사본_$dateTag"
                    }
                    A4PdfAndCompressor.export(
                        context = getApplication(),
                        sides = sides,
                        extraPages = state.extraBundlePages,
                        watermark = state.watermark,
                        targetSize = state.targetSize,
                        format = effectiveFormat,
                        colorMode = effectiveColor,
                        signature = state.signature,
                        cardType = state.cardType,
                        filenameBase = prefix
                    )
                }
                ensureActive()
                if (!state.hasExportedCurrentSession) {
                    trialPrefs.recordExportUsed()
                }
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportResult = result,
                        hasExportedCurrentSession = true,
                        freeRemaining = trialPrefs.getFreeRemaining()
                    )
                }
                onReadyToShare(result)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        statusMessage = "내보내기 파일 생성 중 오류가 발생했습니다: ${t.localizedMessage ?: "알 수 없는 오류"}"
                    )
                }
            } finally {
                _uiState.update { it.copy(isExporting = false) }
            }
        }
    }

    fun dismissPaywall() {
        billingManager.clearMessage()
        _uiState.update { it.copy(showPaywall = false, billingMessage = null) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    /**
     * 공유 완료 또는 세션 종료 시 기기 내 임시 원본·내보내기 캐시를 즉시 삭제한다.
     */
    fun wipeTemporaryCache() {
        val currentState = _uiState.value
        if (currentState.isDetecting || currentState.isExporting) return
        activeDetectionJob?.cancel()
        activeDetectionJob = null
        activeExportJob?.cancel()
        activeExportJob = null
        val cacheDir = getApplication<Application>().cacheDir
        listOf("scans", "exports").forEach { dirName ->
            File(cacheDir, dirName).deleteRecursively()
        }
        _uiState.update {
            ScanUiState(
                freeRemaining = trialPrefs.getFreeRemaining(),
                isLifetimeUnlocked = trialPrefs.isLifetimeUnlocked(),
                statusMessage = "임시 원본과 내보내기 파일을 기기에서 완전히 삭제했습니다."
            )
        }
    }

    override fun onCleared() {
        billingManager.endConnection()
        super.onCleared()
    }
}
