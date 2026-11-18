package com.foldstudio.wallpaper.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldstudio.wallpaper.data.WallpaperRepository
import com.foldstudio.wallpaper.engine.WallpaperAlignmentRenderer
import com.foldstudio.wallpaper.model.FoldDisplayTarget
import com.foldstudio.wallpaper.model.PictureAlignment
import com.foldstudio.wallpaper.model.ScreenDimensions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

@Composable
fun rememberLoadedPreviewImage(
    uriString: String?,
    maxDimension: Int = 1280
): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState<ImageBitmap?>(initialValue = null, key1 = uriString) {
        value = if (uriString == null) {
            null
        } else {
            withContext(Dispatchers.IO) {
                WallpaperRepository.loadBitmapFromUri(context, uriString, maxDimension)
                    ?.asImageBitmap()
            }
        }
    }
    return state
}

@Composable
fun rememberThumbnailBitmap(
    uriString: String,
    maxDimension: Int = 320
): ImageBitmap? {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = uriString) {
        value = withContext(Dispatchers.IO) {
            WallpaperRepository.loadBitmapFromUri(context, uriString, maxDimension)?.asImageBitmap()
        }
    }
    return bmp
}

@Composable
fun FoldBezelPreview(
    target: FoldDisplayTarget,
    screenDimensions: ScreenDimensions,
    image: ImageBitmap?,
    alignment: PictureAlignment,
    isEditingTarget: Boolean,
    showRuleOfThirds: Boolean,
    showHomeOverlay: Boolean,
    onSelectTarget: () -> Unit,
    onAlignmentGestureChange: (PictureAlignment) -> Unit,
    modifier: Modifier = Modifier,
    frameHeight: Dp? = null
) {
    val latestAlignment by rememberUpdatedState(alignment)
    val latestOnChange by rememberUpdatedState(onAlignmentGestureChange)
    val latestImage by rememberUpdatedState(image)
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val borderColor = if (isEditingTarget) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val chipWidthModifier = if (frameHeight != null) {
            Modifier.widthIn(max = (frameHeight * screenDimensions.aspectRatio).coerceAtLeast(88.dp))
        } else {
            Modifier
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (isEditingTarget) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            border = BorderStroke(1.dp, borderColor),
            modifier = chipWidthModifier
                .padding(bottom = 8.dp)
                .clickable { onSelectTarget() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (isEditingTarget) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        )
                )
                Text(
                    text = "${target.shortLabel} • ${screenDimensions.resolutionLabel} (${screenDimensions.aspectLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    fontWeight = if (isEditingTarget) FontWeight.Bold else FontWeight.Medium,
                    color = if (isEditingTarget) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        val frameCorner = if (target == FoldDisplayTarget.COVER_SCREEN) 22.dp else 18.dp
        val screenCorner = if (target == FoldDisplayTarget.COVER_SCREEN) 18.dp else 14.dp
        val frameSizeModifier = if (frameHeight != null) {
            Modifier
                .height(frameHeight)
                .aspectRatio(screenDimensions.aspectRatio)
        } else {
            Modifier
                .weight(1f, fill = false)
                .aspectRatio(screenDimensions.aspectRatio)
        }

        Box(
            modifier = frameSizeModifier
                .clip(RoundedCornerShape(frameCorner))
                .background(Color(0xFF14171E))
                .border(
                    width = if (isEditingTarget) 2.5.dp else 1.5.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(frameCorner)
                )
                .padding(5.dp)
                .clickable { onSelectTarget() }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(screenCorner))
                    .background(Color.Black)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(target) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            onSelectTarget()
                            val img = latestImage ?: return@detectTransformGestures
                            val cur = latestAlignment
                            val dstW = canvasSize.width.toFloat().coerceAtLeast(1f)
                            val dstH = canvasSize.height.toFloat().coerceAtLeast(1f)
                            val srcW = img.width.toFloat()
                            val srcH = img.height.toFloat()

                            val nextZoom = (cur.zoom * zoom).coerceIn(0.5f, 4.0f)
                            val updatedForZoom = cur.copy(zoom = nextZoom)
                            val transform = WallpaperAlignmentRenderer.computeTransformParams(
                                srcWidth = srcW,
                                srcHeight = srcH,
                                dstWidth = dstW,
                                dstHeight = dstH,
                                alignment = updatedForZoom
                            )

                            val scaledW = srcW * transform.scaleX
                            val scaledH = srcH * transform.scaleY
                            val maxShiftX = (abs(dstW - scaledW) / 2f).coerceAtLeast(dstW * 0.25f)
                            val maxShiftY = (abs(dstH - scaledH) / 2f).coerceAtLeast(dstH * 0.25f)

                            val deltaBiasX = (if (scaledW >= dstW) -pan.x else pan.x) / maxShiftX
                            val deltaBiasY = (if (scaledH >= dstH) -pan.y else pan.y) / maxShiftY

                            val nextEffectiveX = (cur.effectiveBiasX + deltaBiasX).coerceIn(-1f, 1f)
                            val nextEffectiveY = (cur.effectiveBiasY + deltaBiasY).coerceIn(-1f, 1f)

                            latestOnChange(
                                cur.copy(
                                    horizontalBias = nextEffectiveX,
                                    verticalBias = nextEffectiveY,
                                    panOffsetX = 0f,
                                    panOffsetY = 0f,
                                    zoom = nextZoom
                                )
                            )
                        }
                    }
            ) {
                if (image != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(Color.Black)

                        val transform = WallpaperAlignmentRenderer.computeTransformParams(
                            srcWidth = image.width.toFloat(),
                            srcHeight = image.height.toFloat(),
                            dstWidth = size.width,
                            dstHeight = size.height,
                            alignment = alignment
                        )

                        withTransform({
                            translate(left = transform.translateX, top = transform.translateY)
                            scale(
                                scaleX = transform.scaleX,
                                scaleY = transform.scaleY,
                                pivot = Offset.Zero
                            )
                        }) {
                            drawImage(image = image)
                        }

                        if (alignment.clampedDim > 0.001f) {
                            drawRect(Color.Black.copy(alpha = alignment.clampedDim))
                        }

                        if (showRuleOfThirds) {
                            val gridColor = Color.White.copy(alpha = 0.35f)
                            drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1f)
                            drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1f)
                            drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1f)
                            drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1f)
                        }

                        // Subtle Galaxy Z Fold inner hinge crease marker
                        if (target == FoldDisplayTarget.MAIN_UNFOLDED) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.16f),
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 2f
                            )
                        }
                    }
                }

                if (showHomeOverlay) {
                    OneUiPreviewOverlay(target = target)
                }

                // Under-display / punch-hole camera cue
                val cameraAlignment = if (target == FoldDisplayTarget.COVER_SCREEN) {
                    Alignment.TopCenter
                } else {
                    Alignment.TopEnd
                }
                Box(
                    modifier = Modifier
                        .align(cameraAlignment)
                        .padding(
                            top = 7.dp,
                            end = if (target == FoldDisplayTarget.MAIN_UNFOLDED) 24.dp else 0.dp
                        )
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xCC050507))
                )

                // Subtle status pill displaying mode & zoom
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "%s • %.2fx",
                            alignment.scaleMode.label,
                            alignment.clampedZoom
                        ),
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun OneUiPreviewOverlay(target: FoldDisplayTarget) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "10:12",
                color = Color.White.copy(alpha = 0.88f),
                fontSize = if (target == FoldDisplayTarget.COVER_SCREEN) 22.sp else 26.sp,
                fontWeight = FontWeight.Light
            )
            Text(
                text = "Wed, Nov 18",
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 9.sp
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val iconCount = if (target == FoldDisplayTarget.COVER_SCREEN) 4 else 6
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(iconCount) {
                    Box(
                        modifier = Modifier
                            .size(if (target == FoldDisplayTarget.COVER_SCREEN) 16.dp else 20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.25f))
                            .border(
                                0.5.dp,
                                Color.White.copy(alpha = 0.4f),
                                RoundedCornerShape(6.dp)
                            )
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(42.dp)
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.6f))
            )
        }
    }
}
