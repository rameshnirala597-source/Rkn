package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.BrushMode
import com.example.ui.theme.CheckerDark
import com.example.ui.theme.CheckerLight
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun PhotoCanvasCard(
    originalBitmap: Bitmap?,
    previewBitmap: Bitmap?,
    isProcessing: Boolean,
    processingLabel: String,
    isCompareMode: Boolean,
    compareFraction: Float,
    brushMode: BrushMode,
    brushSizeFraction: Float,
    hasEdits: Boolean,
    hasTextOverlays: Boolean,
    onUploadClick: () -> Unit,
    onToggleCompare: () -> Unit,
    onCompareFractionChange: (Float) -> Unit,
    onBrushStroke: (Float, Float) -> Unit,
    onMoveTextOverlay: (Float, Float) -> Unit,
    onResetClick: () -> Unit,
    onQuickDownloadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        tonalElevation = 2.dp,
    ) {
        if (originalBitmap == null || previewBitmap == null) {
            EmptyStudioHero(
                isLoading = isProcessing,
                onUploadClick = onUploadClick,
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Main image preview stage
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CheckerDark),
                    contentAlignment = Alignment.Center,
                ) {
                    val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                    val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                    val bmpRatio = previewBitmap.width.toFloat() / previewBitmap.height.toFloat()
                    val containerRatio = containerW / containerH
                    val drawW = if (bmpRatio > containerRatio) containerW else containerH * bmpRatio
                    val drawH = if (bmpRatio > containerRatio) containerW / bmpRatio else containerH
                    val offsetX = (containerW - drawW) / 2f
                    val offsetY = (containerH - drawH) / 2f

                    var touchIndicator by remember { mutableStateOf<Offset?>(null) }

                    // Transparency Checkerboard behind image
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell = 12.dp.toPx()
                        val cols = (size.width / cell).toInt() + 1
                        val rows = (size.height / cell).toInt() + 1
                        for (r in 0..rows) {
                            for (c in 0..cols) {
                                if ((r + c) % 2 == 0) {
                                    drawRect(
                                        color = CheckerLight,
                                        topLeft = Offset(c * cell, r * cell),
                                        size = Size(cell, cell),
                                    )
                                }
                            }
                        }
                    }

                    // Active edited photo
                    val previewImg = remember(previewBitmap) { previewBitmap.asImageBitmap() }
                    val originalImg = remember(originalBitmap) { originalBitmap.asImageBitmap() }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .pointerInput(isCompareMode, brushMode, hasTextOverlays, drawW, drawH) {
                                when {
                                    isCompareMode -> {
                                        detectHorizontalDragGestures { change, _ ->
                                            change.consume()
                                            val frac = ((change.position.x - offsetX) / drawW)
                                                .coerceIn(0.05f, 0.95f)
                                            onCompareFractionChange(frac)
                                        }
                                    }
                                    brushMode != BrushMode.NONE -> {
                                        detectDragGestures(
                                            onDragStart = { pos ->
                                                touchIndicator = pos
                                                val nx = (pos.x - offsetX) / drawW
                                                val ny = (pos.y - offsetY) / drawH
                                                if (nx in 0f..1f && ny in 0f..1f) {
                                                    onBrushStroke(nx, ny)
                                                }
                                            },
                                            onDragEnd = { touchIndicator = null },
                                            onDragCancel = { touchIndicator = null },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                val pos = change.position
                                                touchIndicator = pos
                                                val nx = (pos.x - offsetX) / drawW
                                                val ny = (pos.y - offsetY) / drawH
                                                if (nx in 0f..1f && ny in 0f..1f) {
                                                    onBrushStroke(nx, ny)
                                                }
                                            },
                                        )
                                    }
                                    hasTextOverlays -> {
                                        detectDragGestures { change, _ ->
                                            change.consume()
                                            val nx = (change.position.x - offsetX) / drawW
                                            val ny = (change.position.y - offsetY) / drawH
                                            onMoveTextOverlay(nx, ny)
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            bitmap = previewImg,
                            contentDescription = stringResource(R.string.cd_preview_image),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // Before / After split reveal
                        if (isCompareMode) {
                            val splitPx = offsetX + drawW * compareFraction
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                clipRect(right = splitPx) {
                                    drawImage(
                                        image = originalImg,
                                        dstOffset = IntOffset(offsetX.roundToInt(), offsetY.roundToInt()),
                                        dstSize = androidx.compose.ui.unit.IntSize(
                                            drawW.roundToInt(),
                                            drawH.roundToInt(),
                                        ),
                                    )
                                }
                                // Vertical divider
                                drawLine(
                                    color = Color.White,
                                    start = Offset(splitPx, offsetY),
                                    end = Offset(splitPx, offsetY + drawH),
                                    strokeWidth = 2.5.dp.toPx(),
                                )
                                // Center knob
                                val cy = offsetY + drawH / 2f
                                drawCircle(
                                    color = Color(0xFF10B981),
                                    radius = 15.dp.toPx(),
                                    center = Offset(splitPx, cy),
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 15.dp.toPx(),
                                    center = Offset(splitPx, cy),
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }

                            // Floating Hindi labels
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                OverlayTagPill("पहले (असली)")
                                OverlayTagPill("बाद में (एडिट)")
                            }
                        }

                        // Brush ring feedback cursor
                        touchIndicator?.let { pt ->
                            val radiusPx = (min(drawW, drawH) * brushSizeFraction).coerceAtLeast(14f)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = when (brushMode) {
                                        BrushMode.ERASE_BG -> Color(0xFFF87171)
                                        BrushMode.RESTORE_FG -> Color(0xFF10B981)
                                        else -> Color(0xFF38BDF8)
                                    },
                                    radius = radiusPx,
                                    center = pt,
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                        }

                        // Identity Preservation micro-pill in normal view
                        if (!isCompareMode && brushMode == BrushMode.NONE) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.58f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "पहचान सुरक्षित • ऑफलाइन",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }

                    // ML Kit Processing Overlay
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isProcessing,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.62f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(20.dp),
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(36.dp),
                                )
                                Text(
                                    text = processingLabel.ifBlank { "ऑन-डिवाइस प्रोसेसिंग..." },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                // Compact Action Strip under preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CanvasQuickAction(
                        label = stringResource(R.string.action_upload),
                        icon = Icons.Rounded.AddPhotoAlternate,
                        isActive = false,
                        onClick = onUploadClick,
                        testTag = "change_photo_button",
                        modifier = Modifier.weight(1f),
                    )
                    CanvasQuickAction(
                        label = stringResource(R.string.action_compare),
                        icon = Icons.Rounded.Compare,
                        isActive = isCompareMode,
                        onClick = onToggleCompare,
                        testTag = "compare_toggle_button",
                        modifier = Modifier.weight(1f),
                    )
                    CanvasQuickAction(
                        label = stringResource(R.string.action_reset),
                        icon = Icons.Rounded.Refresh,
                        isActive = false,
                        enabled = hasEdits,
                        onClick = onResetClick,
                        testTag = "reset_photo_button",
                        modifier = Modifier.weight(1f),
                    )
                    CanvasQuickAction(
                        label = "सेव",
                        icon = Icons.Rounded.Download,
                        isActive = true,
                        onClick = onQuickDownloadClick,
                        testTag = "preview_save_button",
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayTagPill(text: String) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.65f),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun CanvasQuickAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val bg = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        isActive -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val content = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        isActive -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = if (isActive && enabled) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        } else null,
        modifier = modifier.testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .height(48.dp)
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = content,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = content,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun EmptyStudioHero(
    isLoading: Boolean,
    onUploadClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    radius = 520f,
                )
            )
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "फोटो लोड हो रही है...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.empty_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.empty_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onUploadClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("hero_upload_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.empty_cta),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroFeatureChip(Icons.Rounded.LayersClear, "BG रिमूवर")
                    HeroFeatureChip(Icons.Rounded.AutoFixHigh, "HD सुधार")
                    HeroFeatureChip(Icons.Rounded.Shield, "₹0 ऑफलाइन")
                }
            }
        }
    }
}

@Composable
private fun HeroFeatureChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
