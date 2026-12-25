package com.example.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CropTransform
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CropStage(
    sourceBitmap: Bitmap?,
    previewBitmap: Bitmap?,
    isPreviewMode: Boolean,
    targetAspectRatio: Float,
    isFreeform: Boolean,
    cornerRadiusDp: Int,
    transform: CropTransform,
    onTransformGesture: (zoomChange: Float, panX: Float, panY: Float, frameW: Float, frameH: Float) -> Unit,
    onFreeformAspectChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val frameCornerRadius = cornerRadiusDp.coerceIn(0, 36).dp
    val accentColor = MaterialTheme.colorScheme.secondary
    val frameBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val stagePaddingPx = with(density) { 20.dp.toPx() }
        val availW = (constraints.maxWidth.toFloat() - stagePaddingPx * 2f).coerceAtLeast(120f)
        val availH = (constraints.maxHeight.toFloat() - stagePaddingPx * 2f).coerceAtLeast(120f)
        val safeTargetRatio = targetAspectRatio.coerceIn(0.35f, 2.8f)

        val (frameW, frameH) = remember(availW, availH, safeTargetRatio) {
            if (availW / availH > safeTargetRatio) {
                val h = availH
                val w = h * safeTargetRatio
                w to h
            } else {
                val w = availW
                val h = w / safeTargetRatio
                w to h
            }
        }

        val frameWDp = with(density) { frameW.toDp() }
        val frameHDp = with(density) { frameH.toDp() }

        if (isPreviewMode && previewBitmap != null) {
            val previewImage = remember(previewBitmap) { previewBitmap.asImageBitmap() }
            Image(
                bitmap = previewImage,
                contentDescription = stringResource(R.string.cd_widget_preview),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(frameWDp, frameHDp)
                    .clip(RoundedCornerShape(frameCornerRadius)),
            )
        } else if (sourceBitmap != null) {
            val sourceImage = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }
            val imageAspect = sourceBitmap.width.toFloat() / sourceBitmap.height.toFloat()

            val baseW: Float
            val baseH: Float
            if (imageAspect > safeTargetRatio) {
                baseH = frameH
                baseW = frameH * imageAspect
            } else {
                baseW = frameW
                baseH = frameW / imageAspect
            }

            val zoom = transform.scale.coerceIn(1f, 6f)
            val maxPanX = max(0f, (baseW * zoom - frameW) / 2f)
            val maxPanY = max(0f, (baseH * zoom - frameH) / 2f)
            val tx = transform.normOffsetX * maxPanX
            val ty = transform.normOffsetY * maxPanY

            val baseWDp = with(density) { baseW.toDp() }
            val baseHDp = with(density) { baseH.toDp() }

            Box(
                modifier = Modifier.size(frameWDp, frameHDp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(frameCornerRadius))
                        .pointerInput(safeTargetRatio, sourceBitmap) {
                            detectTransformGestures { _, pan, zoomChange, _ ->
                                onTransformGesture(zoomChange, pan.x, pan.y, frameW, frameH)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = sourceImage,
                        contentDescription = stringResource(R.string.cd_widget_preview),
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .size(baseWDp, baseHDp)
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = tx
                                translationY = ty
                            },
                    )

                    // Subtle rule-of-thirds crop guide
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val guideColor = Color.White.copy(alpha = 0.22f)
                        val thirdW = size.width / 3f
                        val thirdH = size.height / 3f
                        drawLine(guideColor, Offset(thirdW, 0f), Offset(thirdW, size.height), 1f)
                        drawLine(guideColor, Offset(thirdW * 2f, 0f), Offset(thirdW * 2f, size.height), 1f)
                        drawLine(guideColor, Offset(0f, thirdH), Offset(size.width, thirdH), 1f)
                        drawLine(guideColor, Offset(0f, thirdH * 2f), Offset(size.width, thirdH * 2f), 1f)
                    }
                }

                // Crisp crop boundary frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 1.5.dp,
                            color = if (isFreeform) accentColor else frameBorderColor,
                            shape = RoundedCornerShape(frameCornerRadius),
                        ),
                )

                // Freeform draggable corner handles (48.dp touch target around crisp corner brackets)
                if (isFreeform) {
                    val handleTouchSize = 48.dp
                    val cornerSigns = listOf(
                        Alignment.TopStart to Pair(-1f, -1f),
                        Alignment.TopEnd to Pair(1f, -1f),
                        Alignment.BottomStart to Pair(-1f, 1f),
                        Alignment.BottomEnd to Pair(1f, 1f),
                    )
                    cornerSigns.forEach { (alignment, signs) ->
                        val signX = signs.first
                        val signY = signs.second
                        Box(
                            modifier = Modifier
                                .align(alignment)
                                .offset {
                                    val shift = (12.dp.toPx()).roundToInt()
                                    IntOffset(
                                        x = (signX * shift).roundToInt(),
                                        y = (signY * shift).roundToInt(),
                                    )
                                }
                                .size(handleTouchSize)
                                .pointerInput(safeTargetRatio, availW, availH) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val nextW = (frameW + signX * dragAmount.x * 2f)
                                            .coerceIn(min(availW, 140f), availW)
                                        val nextH = (frameH + signY * dragAmount.y * 2f)
                                            .coerceIn(min(availH, 140f), availH)
                                        val newRatio = (nextW / nextH).coerceIn(0.35f, 2.8f)
                                        onFreeformAspectChange(newRatio)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(18.dp)) {
                                val stroke = 3.dp.toPx()
                                val w = size.width
                                val h = size.height
                                val startX = if (signX < 0) 0f else w
                                val startY = if (signY < 0) 0f else h
                                val endX = if (signX < 0) w else 0f
                                val endY = if (signY < 0) h else 0f
                                drawLine(accentColor, Offset(startX, startY), Offset(endX, startY), stroke)
                                drawLine(accentColor, Offset(startX, startY), Offset(startX, endY), stroke)
                            }
                        }
                    }
                }
            }
        }
    }
}
