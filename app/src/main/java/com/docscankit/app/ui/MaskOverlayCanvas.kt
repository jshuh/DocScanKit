package com.docscankit.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.docscankit.app.model.MaskSource
import com.docscankit.app.model.NormalizedRect
import java.util.UUID
import kotlin.math.roundToInt

/**
 * OSS 문서 스캐너의 CropView 패턴을 응용한 가림 영역 인터랙티브 편집 캔버스.
 * - 기존 가림 영역 탭: 선택/해제
 * - 빈 영역 드래그: 새 가림 영역 추가
 */
@Composable
fun MaskOverlayCanvas(
    bitmap: Bitmap,
    masks: List<NormalizedRect>,
    selectedMaskId: String?,
    onSelectMask: (String?) -> Unit,
    onAddMask: (NormalizedRect) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val aspectRatio = remember(bitmap) {
        if (bitmap.height > 0) bitmap.width.toFloat() / bitmap.height.toFloat() else 1.585f
    }

    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragEnd by remember { mutableStateOf<Offset?>(null) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0F172A))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(masks) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width).coerceIn(0f, 1f)
                        val ny = (offset.y / size.height).coerceIn(0f, 1f)
                        val hit = masks.lastOrNull { r ->
                            nx in r.left..r.right && ny in r.top..r.bottom
                        }
                        onSelectMask(hit?.id)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { start ->
                            dragStart = start
                            dragEnd = start
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragEnd = change.position
                        },
                        onDragEnd = {
                            val s = dragStart
                            val e = dragEnd
                            if (s != null && e != null && size.width > 0 && size.height > 0) {
                                val rect = NormalizedRect(
                                    id = UUID.randomUUID().toString(),
                                    left = (s.x / size.width).coerceIn(0f, 1f),
                                    top = (s.y / size.height).coerceIn(0f, 1f),
                                    right = (e.x / size.width).coerceIn(0f, 1f),
                                    bottom = (e.y / size.height).coerceIn(0f, 1f),
                                    source = MaskSource.USER_MANUAL
                                ).normalized()
                                onAddMask(rect)
                            }
                            dragStart = null
                            dragEnd = null
                        },
                        onDragCancel = {
                            dragStart = null
                            dragEnd = null
                        }
                    )
                }
        ) {
            drawImage(
                image = imageBitmap,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
            )

            for (mask in masks) {
                val r = mask.normalized()
                val left = r.left * size.width
                val top = r.top * size.height
                val w = (r.right - r.left) * size.width
                val h = (r.bottom - r.top) * size.height
                val isSelected = mask.id == selectedMaskId

                // 실제 내보내기 시 덮어쓰일 영구 마스킹 미리보기
                drawRect(
                    color = Color(0xFF111827).copy(alpha = 0.94f),
                    topLeft = Offset(left, top),
                    size = Size(w, h)
                )

                val borderColor = when {
                    isSelected -> Color(0xFF38BDF8)
                    mask.source == MaskSource.OCR_DETECTED -> Color(0xFF10B981)
                    mask.source == MaskSource.LAYOUT_FIXED -> Color(0xFFF59E0B)
                    else -> Color(0xFF94A3B8)
                }
                drawRect(
                    color = borderColor,
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    style = Stroke(width = if (isSelected) 3.dp.toPx() else 1.5.dp.toPx())
                )
            }

            val s = dragStart
            val e = dragEnd
            if (s != null && e != null) {
                val l = minOf(s.x, e.x).coerceIn(0f, size.width)
                val t = minOf(s.y, e.y).coerceIn(0f, size.height)
                val r = maxOf(s.x, e.x).coerceIn(0f, size.width)
                val b = maxOf(s.y, e.y).coerceIn(0f, size.height)
                drawRect(
                    color = Color(0xFF111827).copy(alpha = 0.75f),
                    topLeft = Offset(l, t),
                    size = Size(r - l, b - t)
                )
                drawRect(
                    color = Color(0xFF38BDF8),
                    topLeft = Offset(l, t),
                    size = Size(r - l, b - t),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}
