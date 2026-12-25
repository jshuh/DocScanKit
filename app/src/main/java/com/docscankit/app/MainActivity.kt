package com.docscankit.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.FileProvider
import com.docscankit.app.model.CardSide
import com.docscankit.app.model.ExportResult
import com.docscankit.app.ui.DocScanKitRootScreen
import com.docscankit.app.ui.ScanViewModel
import com.docscankit.app.ui.theme.DocScanKitTheme
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

class MainActivity : ComponentActivity() {

    private val viewModel: ScanViewModel by viewModels()
    private var pendingTargetSide: CardSide? = null

    private val mlKitScannerLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            viewModel.onScanUrisReceived(uris, pendingTargetSide)
        }
        pendingTargetSide = null
    }

    private val galleryMultiLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(2)
    ) { uris: List<Uri> ->
        viewModel.onScanUrisReceived(uris, pendingTargetSide)
        pendingTargetSide = null
    }

    private val gallerySingleLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onScanUrisReceived(listOf(uri), pendingTargetSide)
        }
        pendingTargetSide = null
    }

    private val pdfPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onPdfUriReceived(uri)
        }
    }

    private val shareLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onShareReturned()
    }

    private val bundlePagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.addBundlePagesFromUris(uris)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.billingManager.startConnection()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 법·보안 원칙: 최근 앱 미리보기 및 다른 앱의 화면 캡처 차단
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        handleIncomingShareIntent(intent)

        setContent {
            DocScanKitTheme {
                val state by viewModel.uiState.collectAsState()
                val priceDisplay by viewModel.billingManager.formattedPrice.collectAsState()

                DocScanKitRootScreen(
                    state = state,
                    priceDisplay = priceDisplay,
                    onSelectCardType = viewModel::setCardType,
                    onStartMlKitScan = ::launchMlKitScanner,
                    onPickFromGallery = ::launchGalleryPicker,
                    onPickPdf = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                    onSelectStep = viewModel::setStep,
                    onSelectSide = viewModel::setActiveSide,
                    onSelectMask = viewModel::selectMask,
                    onAddManualMask = viewModel::addManualMask,
                    onDeleteMask = viewModel::deleteMask,
                    onResetMasks = viewModel::resetMasksToAuto,
                    onUpdateWatermark = viewModel::updateWatermark,
                    onUpdateSignature = viewModel::updateSignature,
                    onSelectTargetSize = viewModel::setTargetSize,
                    onSelectFormat = viewModel::setExportFormat,
                    onSelectColorMode = viewModel::setColorMode,
                    onApplyPreset = viewModel::applyPreset,
                    onExportAndShare = {
                        viewModel.generateExport(forceFaxPreset = false) { exportResult ->
                            shareExportedFile(exportResult)
                        }
                    },
                    onExportAndSendFax = {
                        viewModel.generateExport(forceFaxPreset = true) { exportResult ->
                            sendToFaxApp(exportResult)
                        }
                    },
                    onWipeCache = viewModel::wipeTemporaryCache,
                    onSaveToDownloads = viewModel::saveToDownloads,
                    onAddBundlePages = {
                        bundlePagePickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onConfirmConflict = viewModel::confirmConflict,
                    onDismissWipePrompt = viewModel::dismissWipeAfterSharePrompt,
                    onShareAppLink = ::shareAppRecommendation,
                    onLaunchBilling = { viewModel.billingManager.launchPurchaseFlow(this) },
                    onDismissPaywall = viewModel::dismissPaywall,
                    onClearStatus = viewModel::clearStatusMessage
                )
            }
        }
    }

    private fun launchMlKitScanner(targetSide: CardSide?) {
        pendingTargetSide = targetSide
        val limit = if (targetSide == null) 2 else 1
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(limit)
            .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()

        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(this)
            .addOnSuccessListener { intentSender ->
                mlKitScannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener {
                // Play 서비스 스캐너 미지원 시 갤러리 가져오기로 대체
                launchGalleryPicker(targetSide)
            }
    }

    private fun launchGalleryPicker(targetSide: CardSide?) {
        pendingTargetSide = targetSide
        val req = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (targetSide == null) {
            galleryMultiLauncher.launch(req)
        } else {
            gallerySingleLauncher.launch(req)
        }
    }

    private fun shareExportedFile(result: ExportResult) {
        val uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            result.file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = result.format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        shareLauncher.launch(Intent.createChooser(shareIntent, "가려진 신분증 사본 보내기"))
    }

    /**
     * 설치된 모바일 팩스 앱을 우선 탐색해 흑백 고대비 A4 PDF를 전달하고,
     * 미설치 시 팩스 앱 선택용 공유 시트를 연다. (인터넷 권한 없이 온디바이스 원칙 유지)
     */
    private fun sendToFaxApp(result: ExportResult) {
        val uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            result.file
        )
        val knownFaxPackages = listOf(
            "com.danal.fax",
            "kr.co.skb.mobilefax",
            "com.kt.fax",
            "com.mobilefax",
            "kr.co.danal.mobilefax"
        )
        val baseIntent = Intent(Intent.ACTION_SEND).apply {
            type = result.format.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val installedFaxPkg = knownFaxPackages.firstOrNull { pkg ->
            packageManager.getLaunchIntentForPackage(pkg) != null
        }
        if (installedFaxPkg != null) {
            baseIntent.setPackage(installedFaxPkg)
            shareLauncher.launch(baseIntent)
        } else {
            shareLauncher.launch(Intent.createChooser(baseIntent, "팩스를 보낼 앱(모바일 팩스 등)을 선택하세요"))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    @Suppress("DEPRECATION")
    private fun handleIncomingShareIntent(incoming: Intent?) {
        if (incoming == null) return
        val action = incoming.action ?: return
        val uris = when (action) {
            Intent.ACTION_SEND -> listOfNotNull(incoming.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
            Intent.ACTION_SEND_MULTIPLE -> incoming.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
            else -> emptyList()
        }
        if (uris.isEmpty()) return
        val mime = incoming.type ?: ""
        if (mime == "application/pdf") {
            viewModel.onPdfUriReceived(uris.first())
        } else {
            viewModel.onScanUrisReceived(uris.take(2), null)
        }
    }

    private fun shareAppRecommendation() {
        val text = "인터넷 권한 0개로 서버 전송 없이 신분증 주민번호 가리고 A4 PDF·팩스로 보내는 앱 추천합니다!\nhttps://jshuh.github.io/DocScanKit/"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, "신분증 사본 키트 추천하기"))
    }
}
