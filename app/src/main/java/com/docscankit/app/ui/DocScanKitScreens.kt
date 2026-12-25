package com.docscankit.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.docscankit.app.model.CardSide
import com.docscankit.app.model.ExportColorMode
import com.docscankit.app.model.ExportFormat
import com.docscankit.app.model.ExportTargetSize
import com.docscankit.app.model.IdCardType
import com.docscankit.app.model.NormalizedRect
import com.docscankit.app.model.ScanStep
import com.docscankit.app.model.SignatureConfig
import com.docscankit.app.model.SubmissionPreset
import com.docscankit.app.model.WatermarkConfig
import com.docscankit.app.ui.theme.BorderGray
import com.docscankit.app.ui.theme.CardWhite
import com.docscankit.app.ui.theme.GuideAccent
import com.docscankit.app.ui.theme.PrimaryBlue
import com.docscankit.app.ui.theme.PrimaryBlueDark
import com.docscankit.app.ui.theme.PrimaryBlueSoft
import com.docscankit.app.ui.theme.PrimaryDark
import com.docscankit.app.ui.theme.SurfaceBg
import com.docscankit.app.ui.theme.TextMuted
import com.docscankit.app.ui.theme.TextSecondary
import com.docscankit.app.ui.theme.TrustGreen
import com.docscankit.app.ui.theme.TrustGreenBg
import com.docscankit.app.ui.theme.WarningAmber
import com.docscankit.app.ui.theme.WarningAmberBg

@Composable
fun DocScanKitRootScreen(
    state: ScanUiState,
    priceDisplay: String,
    onSelectCardType: (IdCardType) -> Unit,
    onStartMlKitScan: (CardSide?) -> Unit,
    onPickFromGallery: (CardSide?) -> Unit,
    onPickPdf: () -> Unit,
    onSelectStep: (ScanStep) -> Unit,
    onSelectSide: (CardSide) -> Unit,
    onSelectMask: (String?) -> Unit,
    onAddManualMask: (NormalizedRect) -> Unit,
    onDeleteMask: (String) -> Unit,
    onResetMasks: () -> Unit,
    onUpdateWatermark: ((WatermarkConfig) -> WatermarkConfig) -> Unit,
    onUpdateSignature: ((SignatureConfig) -> SignatureConfig) -> Unit,
    onSelectTargetSize: (ExportTargetSize) -> Unit,
    onSelectFormat: (ExportFormat) -> Unit,
    onSelectColorMode: (ExportColorMode) -> Unit,
    onApplyPreset: (SubmissionPreset) -> Unit,
    onExportAndShare: () -> Unit,
    onExportAndSendFax: () -> Unit,
    onWipeCache: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onAddBundlePages: () -> Unit,
    onConfirmConflict: () -> Unit,
    onDismissWipePrompt: () -> Unit,
    onShareAppLink: () -> Unit,
    onLaunchBilling: () -> Unit,
    onDismissPaywall: () -> Unit,
    onClearStatus: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var showGuide by remember { mutableStateOf(false) }
    var guidePage by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            onClearStatus()
        }
    }

    LaunchedEffect(state.step) {
        guidePage = when (state.step) {
            ScanStep.CAPTURE -> 0
            ScanStep.MASK_EDIT -> 1
            ScanStep.EXPORT_PREPARE -> 2
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = SurfaceBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopHeaderBar(
                    state = state,
                    showGuide = showGuide,
                    onToggleGuide = { showGuide = !showGuide },
                    onSelectStep = onSelectStep,
                    onWipeCache = onWipeCache
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (state.step) {
                    ScanStep.CAPTURE -> CaptureScreen(
                        state = state,
                        guideActive = showGuide && guidePage == 0,
                        onSelectCardType = onSelectCardType,
                        onApplyPreset = onApplyPreset,
                        onStartMlKitScan = onStartMlKitScan,
                        onPickFromGallery = onPickFromGallery,
                        onPickPdf = onPickPdf,
                        onProceedToMask = { onSelectStep(ScanStep.MASK_EDIT) }
                    )

                    ScanStep.MASK_EDIT -> MaskEditScreen(
                        state = state,
                        guideActive = showGuide && guidePage == 1,
                        onSelectSide = onSelectSide,
                        onSelectMask = onSelectMask,
                        onAddManualMask = onAddManualMask,
                        onDeleteMask = onDeleteMask,
                        onResetMasks = onResetMasks,
                        onRescanSide = { side -> onStartMlKitScan(side) },
                        onNextExport = { onSelectStep(ScanStep.EXPORT_PREPARE) }
                    )

                    ScanStep.EXPORT_PREPARE -> ExportPrepareScreen(
                        state = state,
                        guideActive = showGuide && guidePage == 2,
                        onUpdateWatermark = onUpdateWatermark,
                        onUpdateSignature = onUpdateSignature,
                        onSelectTargetSize = onSelectTargetSize,
                        onSelectFormat = onSelectFormat,
                        onSelectColorMode = onSelectColorMode,
                        onExportAndShare = onExportAndShare,
                        onExportAndSendFax = onExportAndSendFax,
                        onBackToMask = { onSelectStep(ScanStep.MASK_EDIT) },
                        onWipeCache = onWipeCache,
                        onSaveToDownloads = onSaveToDownloads,
                        onAddBundlePages = onAddBundlePages,
                        onConfirmConflict = onConfirmConflict
                    )
                }

                if (showGuide) {
                    GuideCoachBanner(
                        guidePage = guidePage,
                        onPrev = { guidePage = (guidePage - 1).coerceAtLeast(0) },
                        onNext = {
                            if (guidePage < 2) guidePage++ else showGuide = false
                        },
                        onClose = { showGuide = false },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        if (state.isDetecting || state.isExporting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                contentAlignment = Alignment.Center
            ) {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = CardWhite)) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = PrimaryBlue)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (state.isDetecting) "주민번호·계좌번호 위치 자동 분석 중..." else "A4 규격 변환 및 용량 맞춤 압축 중...",
                            fontWeight = FontWeight.Bold,
                            color = PrimaryDark
                        )
                    }
                }
            }
        }
    }

    if (state.showPaywall) {
        PaywallDialog(
            priceDisplay = priceDisplay,
            billingMessage = state.billingMessage,
            onPurchase = onLaunchBilling,
            onDismiss = onDismissPaywall
        )
    }

    if (state.showWipeAfterSharePrompt) {
        AlertDialog(
            onDismissRequest = onDismissWipePrompt,
            title = { Text("전송 완료 · 원본 즉시 삭제", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "공유가 끝났습니다. 기기 임시 폴더에 남아 있는 신분증 원본과 내보내기 파일을 지금 바로 파기할까요?",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDismissWipePrompt()
                        onWipeCache()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TrustGreen)
                ) {
                    Text("지금 바로 파기")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = onShareAppLink) {
                        Text("지인 추천")
                    }
                    TextButton(onClick = onDismissWipePrompt) {
                        Text("계속 보관")
                    }
                }
            }
        )
    }
}

@Composable
private fun TopHeaderBar(
    state: ScanUiState,
    showGuide: Boolean,
    onToggleGuide: () -> Unit,
    onSelectStep: (ScanStep) -> Unit,
    onWipeCache: () -> Unit
) {
    Surface(modifier = Modifier.statusBarsPadding(), color = CardWhite, shadowElevation = 3.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.linearGradient(listOf(PrimaryBlue, PrimaryBlueDark))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "신분증 사본 키트",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 17.sp,
                            color = PrimaryDark
                        )
                        Text(
                            text = "인터넷 권한 없음 · 100% 기기 내 처리",
                            fontSize = 11.sp,
                            color = TrustGreen,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (showGuide) GuideAccent else PrimaryBlueSoft,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.clickable(onClick = onToggleGuide)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = "사용법 안내",
                                tint = if (showGuide) Color.White else PrimaryBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (showGuide) "안내 끄기" else "사용법",
                                color = if (showGuide) Color.White else PrimaryBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = if (state.isLifetimeUnlocked) TrustGreenBg else PrimaryBlueSoft,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (state.isLifetimeUnlocked) {
                                "평생 이용"
                            } else if (state.freeRemaining > 0) {
                                "무료 ${state.freeRemaining}회"
                            } else {
                                "체험 완료"
                            },
                            color = if (state.isLifetimeUnlocked) TrustGreen else PrimaryBlue,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                    val isBusy = state.isDetecting || state.isExporting
                    if (state.frontCard != null) {
                        IconButton(onClick = onWipeCache, enabled = !isBusy, modifier = Modifier.size(34.dp)) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "임시 파일 즉시 삭제",
                                tint = TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val frontReady = state.frontCard != null
                val isBusy = state.isDetecting || state.isExporting
                StepIndicatorPill(
                    stepNumber = 1,
                    label = "촬영",
                    active = state.step == ScanStep.CAPTURE,
                    completed = frontReady && state.step != ScanStep.CAPTURE,
                    enabled = !isBusy,
                    modifier = Modifier.weight(1f)
                ) { onSelectStep(ScanStep.CAPTURE) }

                StepIndicatorPill(
                    stepNumber = 2,
                    label = "가림 확인",
                    active = state.step == ScanStep.MASK_EDIT,
                    completed = frontReady && state.step == ScanStep.EXPORT_PREPARE,
                    enabled = frontReady && !isBusy,
                    modifier = Modifier.weight(1f)
                ) { onSelectStep(ScanStep.MASK_EDIT) }

                StepIndicatorPill(
                    stepNumber = 3,
                    label = "A4·전송",
                    active = state.step == ScanStep.EXPORT_PREPARE,
                    completed = state.exportResult != null,
                    enabled = frontReady && !isBusy,
                    modifier = Modifier.weight(1f)
                ) { onSelectStep(ScanStep.EXPORT_PREPARE) }
            }
        }
    }
}

@Composable
private fun StepIndicatorPill(
    stepNumber: Int,
    label: String,
    active: Boolean,
    completed: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = when {
        active -> PrimaryBlue
        completed -> TrustGreenBg
        enabled -> Color(0xFFF1F5F9)
        else -> Color(0xFFF8FAFC)
    }
    val textColor = when {
        active -> Color.White
        completed -> TrustGreen
        enabled -> PrimaryDark
        else -> TextMuted
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = if (completed && !active) BorderStroke(1.dp, TrustGreen.copy(alpha = 0.3f)) else null,
        modifier = modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (active) Color.White.copy(alpha = 0.22f) else if (completed) TrustGreen else Color(0xFFE2E8F0)),
                contentAlignment = Alignment.Center
            ) {
                if (completed && !active) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                } else {
                    Text(
                        text = "$stepNumber",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else TextSecondary
                    )
                }
            }
            Spacer(Modifier.width(5.dp))
            Text(text = label, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun GuideCoachBanner(
    guidePage: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (title, body) = when (guidePage) {
        0 -> "1단계 · 문서 선택 후 한 번에 촬영" to "문서 종류와 제출처 프리셋을 고른 뒤, 주황색 원과 화살표가 가리키는 '스캔하기' 버튼을 누르세요."
        1 -> "2단계 · 가림 위치 확인 및 직접 추가" to "자동 가려진 영역을 확인하고, 필요 시 손가락으로 드래그해 추가 가림을 그린 뒤 '다음'을 누르세요."
        else -> "3단계 · 워터마크·용량 맞추고 바로 전송" to "A4 실제 크기 미리보기를 확인하고 '카톡·메일' 또는 '팩스 앱으로 보내기'를 누르면 완료됩니다."
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.5.dp, GuideAccent)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = GuideAccent, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = "사용 안내 ${guidePage + 1}/3",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "닫기", tint = Color(0xFFCBD5E1), modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(body, color = Color(0xFFE2E8F0), fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (guidePage > 0) {
                    TextButton(onClick = onPrev, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                        Text("이전", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    }
                }
                TextButton(onClick = onNext, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                    Text(if (guidePage < 2) "다음 안내 →" else "안내 완료", color = GuideAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun GuideHighlightBox(
    active: Boolean,
    hintText: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (!active) {
        Box(modifier = modifier) { content() }
        return
    }
    val infiniteTransition = rememberInfiniteTransition(label = "guide_pulse")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "pulse_alpha"
    )
    Column(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 4.dp, start = 4.dp)
        ) {
            Canvas(modifier = Modifier.size(22.dp)) {
                drawCircle(color = GuideAccent.copy(alpha = 0.25f * pulse), radius = size.minDimension / 2f)
                drawCircle(color = GuideAccent, radius = size.minDimension / 4f, style = Stroke(width = 2.dp.toPx()))
                val path = Path().apply {
                    moveTo(size.width * 0.5f, size.height * 0.2f)
                    lineTo(size.width * 0.5f, size.height * 0.85f)
                    moveTo(size.width * 0.25f, size.height * 0.62f)
                    lineTo(size.width * 0.5f, size.height * 0.85f)
                    lineTo(size.width * 0.75f, size.height * 0.62f)
                }
                drawPath(path, color = GuideAccent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
            Spacer(Modifier.width(6.dp))
            Surface(color = GuideAccent, shape = RoundedCornerShape(999.dp)) {
                Text(
                    text = hintText,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .border(2.5.dp, GuideAccent.copy(alpha = pulse), RoundedCornerShape(14.dp))
                .padding(2.dp)
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CaptureScreen(
    state: ScanUiState,
    guideActive: Boolean,
    onSelectCardType: (IdCardType) -> Unit,
    onApplyPreset: (SubmissionPreset) -> Unit,
    onStartMlKitScan: (CardSide?) -> Unit,
    onPickFromGallery: (CardSide?) -> Unit,
    onPickPdf: () -> Unit,
    onProceedToMask: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = TrustGreenBg),
                border = BorderStroke(1.dp, TrustGreen.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = TrustGreen)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "문서는 기기에서 처리 · 화면 캡처 차단",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = TrustGreen
                        )
                        Text(
                            text = "모든 인식·가림·PDF 변환은 휴대폰 안에서만 처리되며 공유 후 즉시 삭제할 수 있습니다.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF065F46)
                        )
                        val context = androidx.compose.ui.platform.LocalContext.current
                        androidx.compose.material3.TextButton(onClick = {
                            val url = android.net.Uri.parse("https://jshuh.github.io/DocScanKit/privacy.html")
                            try {
                                context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, url))
                            } catch (_: android.content.ActivityNotFoundException) {
                                android.widget.Toast.makeText(context, url.toString(), android.widget.Toast.LENGTH_LONG).show()
                            }
                        }) { Text("개인정보처리방침") }
                    }
                }
            }

            SectionCard(title = "1) 문서 · 신분증 종류") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    IdCardType.entries.forEach { type ->
                        FilterChip(
                            selected = state.cardType == type,
                            onClick = { onSelectCardType(type) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueSoft,
                                selectedLabelColor = PrimaryBlue
                            ),
                            label = { Text("${type.label} (${type.ratioText})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }
            }

            SectionCard(title = "2) 제출처 원터치 프리셋 (선택)") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SubmissionPreset.entries.filter { it != SubmissionPreset.NONE }.forEach { preset ->
                        FilterChip(
                            selected = state.selectedPreset == preset,
                            onClick = { onApplyPreset(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueSoft,
                                selectedLabelColor = PrimaryBlue
                            ),
                            label = { Text("${preset.label} · ${preset.targetSize.label}", fontSize = 12.sp) }
                        )
                    }
                }
            }

            GuideHighlightBox(
                active = guideActive,
                hintText = "여기를 눌러 앞·뒷면을 한 번에 스캔하세요"
            ) {
                Button(
                    onClick = { onStartMlKitScan(null) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
                ) {
                    Icon(Icons.Default.AddAPhoto, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("앞면 · 뒷면 한 번에 스캔하기", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (state.cardType == IdCardType.RESIDENT_COPY) {
                OutlinedButton(
                    onClick = onPickPdf,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, PrimaryBlue)
                ) {
                    Text("📄 주민등록등본 PDF 불러오기 (자동 주민번호 가림)", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SideSlotCard(
                    title = "앞면 (필수)",
                    captured = state.frontCard,
                    onCamera = { onStartMlKitScan(CardSide.FRONT) },
                    onGallery = { onPickFromGallery(CardSide.FRONT) },
                    modifier = Modifier.weight(1f)
                )
                SideSlotCard(
                    title = "뒷면 (선택)",
                    captured = state.backCard,
                    onCamera = { onStartMlKitScan(CardSide.BACK) },
                    onGallery = { onPickFromGallery(CardSide.BACK) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (!state.scannerModuleReady) {
                Text(
                    text = "Google Play 스캐너 모듈을 백그라운드에서 준비 중입니다. 바로 사용하려면 '갤러리' 버튼을 이용할 수 있습니다.",
                    fontSize = 12.sp,
                    color = WarningAmber
                )
            }
        }

        if (state.frontCard != null) {
            Surface(color = CardWhite, shadowElevation = 8.dp) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Button(
                        onClick = onProceedToMask,
                        colors = ButtonDefaults.buttonColors(containerColor = TrustGreen),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("다음: 자동 가림 확인하기 →", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        border = BorderStroke(1.dp, BorderGray)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryDark)
            content()
        }
    }
}

@Composable
private fun SideSlotCard(
    title: String,
    captured: com.docscankit.app.model.CapturedCardSide?,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (captured != null) TrustGreen.copy(alpha = 0.45f) else BorderGray),
        colors = CardDefaults.cardColors(containerColor = CardWhite)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = PrimaryDark)
                Spacer(Modifier.weight(1f))
                if (captured != null) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = TrustGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (captured != null) {
                Image(
                    bitmap = captured.bitmap.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.585f)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.585f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceBg),
                    contentAlignment = Alignment.Center
                ) {
                    Text("미촬영", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onCamera,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Text("스캔", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onGallery,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("갤러리", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun MaskEditScreen(
    state: ScanUiState,
    guideActive: Boolean,
    onSelectSide: (CardSide) -> Unit,
    onSelectMask: (String?) -> Unit,
    onAddManualMask: (NormalizedRect) -> Unit,
    onDeleteMask: (String) -> Unit,
    onResetMasks: () -> Unit,
    onRescanSide: (CardSide) -> Unit,
    onNextExport: () -> Unit
) {
    val activeCard = if (state.activeSide == CardSide.FRONT) state.frontCard else state.backCard

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TabRow(
                selectedTabIndex = if (state.activeSide == CardSide.FRONT) 0 else 1,
                containerColor = CardWhite,
                modifier = Modifier.clip(RoundedCornerShape(12.dp))
            ) {
                Tab(
                    selected = state.activeSide == CardSide.FRONT,
                    onClick = { onSelectSide(CardSide.FRONT) },
                    text = { Text("앞면 (${state.frontCard?.masks?.size ?: 0}개 가림)", fontWeight = FontWeight.Bold) }
                )
                Tab(
                    selected = state.activeSide == CardSide.BACK,
                    onClick = { onSelectSide(CardSide.BACK) },
                    text = { Text("뒷면 (${state.backCard?.masks?.size ?: 0}개 가림)", fontWeight = FontWeight.Bold) }
                )
            }

            if (activeCard == null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardWhite),
                    border = BorderStroke(1.dp, BorderGray)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("${state.activeSide.label}이 아직 촬영되지 않았습니다.", color = TextSecondary)
                        Button(onClick = { onRescanSide(state.activeSide) }) {
                            Text("${state.activeSide.label} 스캔하기")
                        }
                    }
                }
            } else {
                val conflictMsg = activeCard.detectionResult?.conflictMessage
                if (conflictMsg != null) {
                    Surface(
                        color = WarningAmberBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber)
                            Spacer(Modifier.width(8.dp))
                            Text(conflictMsg, fontSize = 12.sp, color = Color(0xFF92400E))
                        }
                    }
                }

                Text(
                    text = "드래그해 가림 영역을 추가하고, 박스를 탭해 선택 후 삭제할 수 있습니다. (내보내기 시 픽셀 영구 덮어쓰기)",
                    fontSize = 12.sp,
                    color = TextSecondary
                )

                MaskOverlayCanvas(
                    bitmap = activeCard.bitmap,
                    masks = activeCard.masks,
                    selectedMaskId = state.selectedMaskId,
                    onSelectMask = onSelectMask,
                    onAddMask = onAddManualMask
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onResetMasks, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("자동 가림 초기화", fontSize = 12.sp)
                    }
                    val selId = state.selectedMaskId
                    OutlinedButton(
                        onClick = { if (selId != null) onDeleteMask(selId) },
                        enabled = selId != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("선택 영역 삭제", fontSize = 12.sp)
                    }
                }
            }
        }

        Surface(color = CardWhite, shadowElevation = 8.dp) {
            Box(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                GuideHighlightBox(
                    active = guideActive,
                    hintText = "가림 확인이 끝나면 여기를 누르세요"
                ) {
                    Button(
                        onClick = onNextExport,
                        enabled = state.frontCard != null,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("다음: A4 실제 크기 배치 및 전송 →", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportPrepareScreen(
    state: ScanUiState,
    guideActive: Boolean,
    onUpdateWatermark: ((WatermarkConfig) -> WatermarkConfig) -> Unit,
    onUpdateSignature: ((SignatureConfig) -> SignatureConfig) -> Unit,
    onSelectTargetSize: (ExportTargetSize) -> Unit,
    onSelectFormat: (ExportFormat) -> Unit,
    onSelectColorMode: (ExportColorMode) -> Unit,
    onExportAndShare: () -> Unit,
    onExportAndSendFax: () -> Unit,
    onBackToMask: () -> Unit,
    onWipeCache: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onAddBundlePages: () -> Unit,
    onConfirmConflict: () -> Unit
) {
    val purposes = listOf("본인 확인 제출용", "취업 서류 제출용", "임대차 계약용", "대출 심사용", "통신 가입용")

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                border = BorderStroke(1.dp, BorderGray),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("A4 실제 크기 배치 미리보기 (85.6 × 54 mm)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PrimaryDark)
                    var showRawCompare by remember { mutableStateOf(false) }
                    Spacer(Modifier.height(6.dp))
                    FilterChip(
                        selected = showRawCompare,
                        onClick = { showRawCompare = !showRawCompare },
                        label = { Text(if (showRawCompare) "🔍 원본 사진 보는 중 (탭하여 결과 복귀)" else "🔍 가림·보정 전/후 비교하기", fontSize = 11.5.sp) }
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(170.dp)
                            .aspectRatio(595f / 842f)
                            .background(Color.White)
                            .border(1.dp, BorderGray, RoundedCornerShape(4.dp))
                            .clip(RoundedCornerShape(4.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        val previewBmp = if (showRawCompare) state.frontCard?.bitmap else state.a4PreviewBitmap
                        if (previewBmp != null) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = "A4 라이브 미리보기",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawRect(color = Color(0xFFCBD5E1), style = Stroke(width = 2f))
                                val cardW = size.width * (85.6f / 210f)
                                val cardH = size.height * (54f / 297f)
                                val left = (size.width - cardW) / 2f
                                val hasBack = state.backCard != null
                                val gap = size.height * 0.04f
                                val totalH = if (hasBack) cardH * 2 + gap else cardH
                                val top1 = (size.height - totalH) / 2f
                                val cardFill = if (state.colorMode == ExportColorMode.FAX_BW) Color(0xFFD1D5DB) else Color(0xFFE2E8F0)
                                drawRect(color = cardFill, topLeft = Offset(left, top1), size = Size(cardW, cardH))
                                drawRect(color = Color(0xFF64748B), topLeft = Offset(left, top1), size = Size(cardW, cardH), style = Stroke(width = 1.5f))
                                if (hasBack) {
                                    val top2 = top1 + cardH + gap
                                    drawRect(color = cardFill, topLeft = Offset(left, top2), size = Size(cardW, cardH))
                                    drawRect(color = Color(0xFF64748B), topLeft = Offset(left, top2), size = Size(cardW, cardH), style = Stroke(width = 1.5f))
                                }
                            }
                        }
                    }
                    if (state.colorMode == ExportColorMode.FAX_BW) {
                        Spacer(Modifier.height(6.dp))
                        Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(999.dp)) {
                            Text(
                                text = "📠 팩스 수신 예상 화질 (그림자 제거·고대비 흑백 적용됨)",
                                fontSize = 10.5.sp,
                                color = PrimaryDark,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (state.watermark.enabled && state.watermark.formattedLine().isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "워터마크: ${state.watermark.formattedLine()}",
                            fontSize = 11.sp,
                            color = PrimaryBlue,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            SectionCard(title = "제출처 · 날짜 워터마크") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("제출처·날짜 워터마크 포함", fontSize = 13.sp, color = TextSecondary)
                    Switch(
                        checked = state.watermark.enabled,
                        onCheckedChange = { checked -> onUpdateWatermark { it.copy(enabled = checked) } }
                    )
                }

                if (state.watermark.enabled) {
                    OutlinedTextField(
                        value = state.watermark.recipient,
                        onValueChange = { v -> onUpdateWatermark { it.copy(recipient = v) } },
                        label = { Text("제출처 (예: ○○회사 인사팀)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        purposes.forEach { p ->
                            FilterChip(
                                selected = state.watermark.purpose == p,
                                onClick = { onUpdateWatermark { it.copy(purpose = p) } },
                                label = { Text(p, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            SectionCard(title = "서명 · 도장 합성 (선택)") {
                var showSignaturePad by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("우측 하단 전자도장 / 서명 넣기", fontSize = 13.sp, color = TextSecondary)
                    Switch(
                        checked = state.signature.enabled,
                        onCheckedChange = { checked -> onUpdateSignature { it.copy(enabled = checked) } }
                    )
                }
                if (state.signature.enabled) {
                    OutlinedTextField(
                        value = state.signature.stampName,
                        onValueChange = { v -> onUpdateSignature { it.copy(stampName = v.take(3)) } },
                        label = { Text("도장 이름 (예: 홍길동, 최대 3자)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showSignaturePad = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                if (state.signature.signatureBitmap != null) "✍️ 서명 다시 그리기" else "✍️ 손글씨 서명 그리기",
                                fontSize = 12.sp
                            )
                        }
                        if (state.signature.signatureBitmap != null) {
                            OutlinedButton(
                                onClick = { onUpdateSignature { it.copy(signatureBitmap = null) } }
                            ) {
                                Text("서명 삭제", fontSize = 12.sp)
                            }
                        }
                    }
                }
                if (showSignaturePad) {
                    SignaturePadDialog(
                        onDismiss = { showSignaturePad = false },
                        onSave = { bmp ->
                            onUpdateSignature { it.copy(enabled = true, signatureBitmap = bmp) }
                            showSignaturePad = false
                        }
                    )
                }
            }

            SectionCard(title = "용량 · 형식 · 색상") {
                Text("목표 파일 용량", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportTargetSize.entries.forEach { size ->
                        FilterChip(
                            selected = state.targetSize == size,
                            onClick = { onSelectTargetSize(size) },
                            label = { Text(size.label, fontSize = 12.sp) }
                        )
                    }
                }

                Text("파일 형식", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        FilterChip(
                            selected = state.exportFormat == fmt,
                            onClick = { onSelectFormat(fmt) },
                            label = { Text(fmt.label, fontSize = 12.sp) }
                        )
                    }
                }

                Text("색상 모드", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportColorMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.colorMode == mode,
                            onClick = { onSelectColorMode(mode) },
                            label = { Text(mode.label, fontSize = 12.sp) }
                        )
                    }
                }
            }

            state.exportResult?.let { res ->
                val kb = res.sizeBytes / 1024
                Text(
                    text = "생성 완료: ${res.file.name} (${kb} KB · 품질 ${res.qualityUsed}% · EXIF 제거됨)",
                    fontSize = 12.sp,
                    color = TrustGreen,
                    fontWeight = FontWeight.Bold
                )
            }

            // 제출 서류 묶음 (신분증 + 통장 + 등본 합치기)
            SectionCard(title = "제출 서류 묶음 (추가 페이지 ${state.extraBundlePages.size}쪽)") {
                Text(
                    text = "신분증 외에 통장 사본·등본 이미지를 추가해 1개 PDF로 묶어 보낼 수 있습니다.",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                OutlinedButton(onClick = onAddBundlePages, modifier = Modifier.fillMaxWidth()) {
                    Text("➕ 서류 페이지 추가 (통장·등본 이미지)", fontSize = 12.5.sp)
                }
            }

            // 실제 파일·마스크 검증 기반 제출 전 체크리스트
            val hasMask = (state.frontCard?.masks?.isNotEmpty() == true)
            val hasUnconfirmedConflict = (state.frontCard?.detectionResult?.hasConflict == true) && !state.conflictConfirmed
            val res = state.exportResult
            SectionCard(title = "제출 전 실제 검증") {
                DiagCheckRow(
                    ok = hasMask && !hasUnconfirmedConflict,
                    text = when {
                        !hasMask -> "가림 영역이 없습니다 (2단계에서 확인 필요)"
                        hasUnconfirmedConflict -> "OCR·규격 불일치 경고 — 가림 위치를 확인해 주세요"
                        else -> "가림 영역 ${state.frontCard?.masks?.size ?: 0}개 설정됨 (직접 확인 권장)"
                    }
                )
                if (hasUnconfirmedConflict) {
                    TextButton(onClick = onConfirmConflict, contentPadding = PaddingValues(0.dp)) {
                        Text("✓ 가림 위치 직접 확인 완료", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (res != null) {
                    DiagCheckRow(
                        ok = res.withinSizeLimit,
                        text = "실제 파일 용량: ${res.sizeBytes / 1024} KB (${res.pageCount}페이지 · ${if (res.withinSizeLimit) "기준 충족" else "기준 초과"})"
                    )
                    DiagCheckRow(
                        ok = res.verifiedReadable && res.hasNoGpsExif,
                        text = if (res.verifiedReadable && res.hasNoGpsExif) "파일 열기 정상 · GPS/EXIF 위치정보 없음 확인" else "파일 검증 오류"
                    )
                } else {
                    DiagCheckRow(
                        ok = true,
                        text = "내보내기 시 ${state.targetSize.label} 실측 압축 및 GPS 제거 자동 검증"
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onBackToMask, modifier = Modifier.weight(1f)) {
                    Text("← 가림 수정")
                }
                OutlinedButton(onClick = onSaveToDownloads, modifier = Modifier.weight(1f)) {
                    Text("💾 다운로드 저장")
                }
                OutlinedButton(onClick = onWipeCache, modifier = Modifier.weight(1f)) {
                    Text("원본 삭제")
                }
            }
        }

        Surface(color = CardWhite, shadowElevation = 10.dp) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GuideHighlightBox(
                    active = guideActive,
                    hintText = "여기를 눌러 카톡·메일 또는 팩스로 전송하세요"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onExportAndShare,
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("카톡 · 메일로 바로 보내기", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = onExportAndSendFax,
                            modifier = Modifier.fillMaxWidth().height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, PrimaryBlue)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("팩스 앱으로 보내기 (흑백 고대비 PDF)", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagCheckRow(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            imageVector = if (ok) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (ok) TrustGreen else WarningAmber,
            modifier = Modifier.size(16.dp)
        )
        Text(text = text, fontSize = 12.sp, color = if (ok) PrimaryDark else WarningAmber, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PaywallDialog(
    priceDisplay: String,
    billingMessage: String?,
    onPurchase: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("평생 이용권 안내", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("무료 1회 체험을 완료하셨습니다.", fontWeight = FontWeight.SemiBold)
                Surface(
                    color = PrimaryBlueSoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "타사 스캔 앱 연간 구독 ₩49,000~80,000 대비\n단 한 번 $priceDisplay 결제로 평생 무제한!",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlueDark,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "• 문서 처리는 기기에서 진행됩니다.\n• 결제와 구매 복원에는 인터넷 연결이 필요합니다.\n• 구독·자동 갱신·광고 없음",
                    fontSize = 12.5.sp,
                    color = TextSecondary
                )
                if (billingMessage != null) {
                    Surface(
                        color = WarningAmberBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.4f))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber)
                            Spacer(Modifier.width(8.dp))
                            Text(billingMessage, fontSize = 12.sp, color = Color(0xFF92400E))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onPurchase) {
                Text("$priceDisplay 평생 잠금 해제")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("닫기")
            }
        }
    )
}

@Composable
private fun SignaturePadDialog(
    onDismiss: () -> Unit,
    onSave: (android.graphics.Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasWidth by remember { mutableIntStateOf(480) }
    var canvasHeight by remember { mutableIntStateOf(220) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("손글씨 서명 그리기", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("아래 흰색 영역에 손가락으로 서명을 그려 주세요.", fontSize = 12.sp, color = TextSecondary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .border(1.dp, BorderGray, RoundedCornerShape(10.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { start -> activeStroke = listOf(start) },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        activeStroke = activeStroke + change.position
                                    },
                                    onDragEnd = {
                                        if (activeStroke.size >= 2) {
                                            strokes.add(activeStroke)
                                        }
                                        activeStroke = emptyList()
                                    }
                                )
                            }
                    ) {
                        canvasWidth = size.width.toInt().coerceAtLeast(1)
                        canvasHeight = size.height.toInt().coerceAtLeast(1)
                        val allStrokes = strokes + listOf(activeStroke)
                        for (s in allStrokes) {
                            if (s.size < 2) continue
                            val path = Path().apply {
                                moveTo(s.first().x, s.first().y)
                                for (pt in s.drop(1)) lineTo(pt.x, pt.y)
                            }
                            drawPath(
                                path = path,
                                color = PrimaryDark,
                                style = Stroke(width = 5f, cap = StrokeCap.Round)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = strokes.isNotEmpty(),
                onClick = {
                    val bmp = android.graphics.Bitmap.createBitmap(
                        480,
                        220,
                        android.graphics.Bitmap.Config.ARGB_8888
                    )
                    val canvas = android.graphics.Canvas(bmp)
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.rgb(15, 23, 42)
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = 6f
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        strokeJoin = android.graphics.Paint.Join.ROUND
                    }
                    val sx = 480f / canvasWidth.toFloat()
                    val sy = 220f / canvasHeight.toFloat()
                    for (s in strokes) {
                        if (s.size < 2) continue
                        val p = android.graphics.Path().apply {
                            moveTo(s.first().x * sx, s.first().y * sy)
                            for (pt in s.drop(1)) lineTo(pt.x * sx, pt.y * sy)
                        }
                        canvas.drawPath(p, paint)
                    }
                    onSave(bmp)
                }
            ) {
                Text("서명 적용")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { strokes.clear() }) { Text("지우기") }
                TextButton(onClick = onDismiss) { Text("취소") }
            }
        }
    )
}
