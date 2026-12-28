package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AdjustmentParams
import com.example.model.BackgroundOption
import com.example.model.BrushMode
import com.example.model.ColorFilterPreset
import com.example.model.StudioPresets

@Composable
fun BackgroundToolPanel(
    selected: BackgroundOption,
    hasMask: Boolean,
    adjustments: AdjustmentParams,
    onSelectBackground: (BackgroundOption) -> Unit,
    onPickCustomBg: () -> Unit,
    onAdjustmentsChange: ((AdjustmentParams) -> AdjustmentParams) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Quick Core Actions Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BgActionTile(
                label = "पारदर्शी PNG",
                icon = Icons.Rounded.LayersClear,
                isSelected = selected is BackgroundOption.Transparent,
                onClick = { onSelectBackground(BackgroundOption.Transparent) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bg_transparent_button"),
            )
            BgActionTile(
                label = "पोर्ट्रेट ब्लर",
                icon = Icons.Rounded.BlurOn,
                isSelected = selected is BackgroundOption.BlurOriginal,
                onClick = { onSelectBackground(BackgroundOption.BlurOriginal(adjustments.blurStrength)) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bg_blur_button"),
            )
            BgActionTile(
                label = "असली फोटो",
                icon = Icons.Rounded.Image,
                isSelected = selected is BackgroundOption.Original,
                onClick = { onSelectBackground(BackgroundOption.Original) },
                modifier = Modifier.weight(1f),
            )
        }

        // Real Bundled Studio Scenes (Coil AsyncImage with LocalInspectionMode guard)
        Text(
            text = "स्टूडियो और सीनिक बैकग्राउंड (100% ऑफलाइन)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp),
        ) {
            // Custom gallery photo tile
            item {
                val isCustom = selected is BackgroundOption.CustomPhoto
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clickable(onClick = onPickCustomBg),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                width = if (isCustom) 2.5.dp else 1.dp,
                                color = if (isCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "गैलरी से बैकग्राउंड चुनें",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "गैलरी से",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            items(StudioPresets.bundledScenes, key = { it.id }) { scene ->
                val isSelected = selected is BackgroundOption.BundledScene && selected.id == scene.id
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(scene.resId)
                } else null

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clickable { onSelectBackground(scene) }
                        .testTag("bg_scene_${scene.id}"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp),
                            ),
                    ) {
                        AsyncImage(
                            model = scene.resId,
                            contentDescription = scene.labelHindi,
                            placeholder = previewPainter,
                            error = previewPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = scene.labelHindi,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Solid Studio & Passport Colors
        Text(
            text = "सॉलिड और पासपोर्ट रंग",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(StudioPresets.solidColors, key = { it.id }) { swatch ->
                val isSelected = selected is BackgroundOption.SolidColor && selected.id == swatch.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable { onSelectBackground(swatch) }
                        .testTag("bg_color_${swatch.id}"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(swatch.colorArgb))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = swatch.labelHindi.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            items(StudioPresets.gradients, key = { it.id }) { grad ->
                val isSelected = selected is BackgroundOption.Gradient && selected.id == grad.id
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { onSelectBackground(grad) },
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(grad.topColorArgb), Color(grad.bottomColorArgb))
                                )
                            )
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = CircleShape,
                            )
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = grad.labelHindi,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Mask refinement sliders when background is replaced
        if (hasMask && selected.requiresMask) {
            if (selected is BackgroundOption.BlurOriginal) {
                LabeledSliderRow(
                    label = "ब्लर की गहराई",
                    valueText = "${adjustments.blurStrength}",
                    value = adjustments.blurStrength.toFloat(),
                    range = 4f..34f,
                    onValueChange = { v -> onAdjustmentsChange { it.copy(blurStrength = v.toInt()) } },
                )
            }
            LabeledSliderRow(
                label = "कटआउट थ्रेशोल्ड",
                valueText = String.format("%.2f", adjustments.maskThreshold),
                value = adjustments.maskThreshold,
                range = 0.20f..0.80f,
                onValueChange = { v -> onAdjustmentsChange { it.copy(maskThreshold = v) } },
            )
            LabeledSliderRow(
                label = "किनारा कोमलता",
                valueText = String.format("%.2f", adjustments.maskFeather),
                value = adjustments.maskFeather,
                range = 0.03f..0.40f,
                onValueChange = { v -> onAdjustmentsChange { it.copy(maskFeather = v) } },
            )
        }
    }
}

@Composable
private fun BgActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun AdjustToolPanel(
    selectedFilter: ColorFilterPreset,
    adjustments: AdjustmentParams,
    onSelectFilter: (ColorFilterPreset) -> Unit,
    onAdjustmentsChange: ((AdjustmentParams) -> AdjustmentParams) -> Unit,
    onStartAdjustDrag: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "कलर और वातावरण प्रीसेट",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = { onSelectFilter(ColorFilterPreset.AUTO_ENHANCE) },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("auto_enhance_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoFixHigh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text("ऑटो HD सुधार", style = MaterialTheme.typography.labelMedium)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ColorFilterPreset.entries, key = { it.name }) { preset ->
                val isSelected = selectedFilter == preset
                Surface(
                    onClick = { onSelectFilter(preset) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = preset.emoji,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = preset.labelHindi,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        LabeledSliderRow(
            label = "चमक (Brightness)",
            valueText = "${adjustments.brightness.toInt()}",
            value = adjustments.brightness,
            range = -50f..50f,
            onValueChange = { v -> onAdjustmentsChange { it.copy(brightness = v) } },
            onValueChangeFinished = onStartAdjustDrag,
        )
        LabeledSliderRow(
            label = "कंट्रास्ट (Contrast)",
            valueText = String.format("%.2f", adjustments.contrast),
            value = adjustments.contrast,
            range = 0.7f..1.5f,
            onValueChange = { v -> onAdjustmentsChange { it.copy(contrast = v) } },
            onValueChangeFinished = onStartAdjustDrag,
        )
        LabeledSliderRow(
            label = "रंग गहराई (Saturation)",
            valueText = String.format("%.2f", adjustments.saturation),
            value = adjustments.saturation,
            range = 0f..1.8f,
            onValueChange = { v -> onAdjustmentsChange { it.copy(saturation = v) } },
            onValueChangeFinished = onStartAdjustDrag,
        )
        LabeledSliderRow(
            label = "गर्माहट (Warmth)",
            valueText = "${adjustments.warmth.toInt()}",
            value = adjustments.warmth,
            range = -35f..35f,
            onValueChange = { v -> onAdjustmentsChange { it.copy(warmth = v) } },
            onValueChangeFinished = onStartAdjustDrag,
        )
        LabeledSliderRow(
            label = "तीक्ष्णता (Sharpness)",
            valueText = "${(adjustments.sharpness * 100).toInt()}%",
            value = adjustments.sharpness,
            range = 0f..1f,
            onValueChange = { v -> onAdjustmentsChange { it.copy(sharpness = v) } },
            onValueChangeFinished = onStartAdjustDrag,
        )
    }
}

@Composable
fun BrushToolPanel(
    brushMode: BrushMode,
    brushSizeFraction: Float,
    overlayCount: Int,
    onSelectMode: (BrushMode) -> Unit,
    onBrushSizeChange: (Float) -> Unit,
    onResetMask: () -> Unit,
    onOpenAddText: () -> Unit,
    onDeleteLastText: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "फोटो सुधार ब्रश (फोटो पर उँगली चलाकर इस्तेमाल करें)",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BrushModeCard(
                label = "मिटाएं",
                icon = Icons.Rounded.LayersClear,
                isSelected = brushMode == BrushMode.ERASE_BG,
                onClick = {
                    onSelectMode(if (brushMode == BrushMode.ERASE_BG) BrushMode.NONE else BrushMode.ERASE_BG)
                },
                modifier = Modifier.weight(1f),
            )
            BrushModeCard(
                label = "वापस लाएं",
                icon = Icons.Rounded.Brush,
                isSelected = brushMode == BrushMode.RESTORE_FG,
                onClick = {
                    onSelectMode(if (brushMode == BrushMode.RESTORE_FG) BrushMode.NONE else BrushMode.RESTORE_FG)
                },
                modifier = Modifier.weight(1f),
            )
            BrushModeCard(
                label = "धब्बा छुपाएं",
                icon = Icons.Rounded.Healing,
                isSelected = brushMode == BrushMode.HEAL_BLUR,
                onClick = {
                    onSelectMode(if (brushMode == BrushMode.HEAL_BLUR) BrushMode.NONE else BrushMode.HEAL_BLUR)
                },
                modifier = Modifier.weight(1f),
            )
        }

        if (brushMode != BrushMode.NONE) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = brushMode.hintHindi,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }
            LabeledSliderRow(
                label = "ब्रश का आकार",
                valueText = "${(brushSizeFraction * 100).toInt()}%",
                value = brushSizeFraction,
                range = 0.025f..0.13f,
                onValueChange = onBrushSizeChange,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onOpenAddText,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("add_text_overlay_button"),
            ) {
                Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("हिंदी टेक्स्ट जोड़ें")
            }

            if (overlayCount > 0) {
                TextButton(
                    onClick = onDeleteLastText,
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("टेक्स्ट हटाएं")
                }
            }

            TextButton(
                onClick = onResetMask,
                modifier = Modifier.height(48.dp),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("ब्रश रीसेट")
            }
        }
    }
}

@Composable
private fun BrushModeCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
        )
    }
}
