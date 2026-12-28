package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.PhotoExporter
import com.example.model.ExportFormat
import com.example.model.ExportState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    previewBitmap: Bitmap?,
    exportState: ExportState,
    onDismiss: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onShare: (ExportFormat) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.export_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            if (previewBitmap != null) {
                Text(
                    text = "रिज़ॉल्यूशन: ${previewBitmap.width} × ${previewBitmap.height} px • वॉटरमार्क फ्री • ₹0",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            ExportFormatCard(
                title = stringResource(R.string.export_png_title),
                desc = stringResource(R.string.export_png_desc),
                sizeEstimate = previewBitmap?.let { PhotoExporter.estimateByteSizeLabel(it, ExportFormat.PNG) } ?: "",
                format = ExportFormat.PNG,
                enabled = exportState !is ExportState.Saving,
                onDownload = { onExport(ExportFormat.PNG) },
                onShare = { onShare(ExportFormat.PNG) },
                testTag = "export_png_button",
            )

            ExportFormatCard(
                title = stringResource(R.string.export_jpg_title),
                desc = stringResource(R.string.export_jpg_desc),
                sizeEstimate = previewBitmap?.let { PhotoExporter.estimateByteSizeLabel(it, ExportFormat.JPG) } ?: "",
                format = ExportFormat.JPG,
                enabled = exportState !is ExportState.Saving,
                onDownload = { onExport(ExportFormat.JPG) },
                onShare = { onShare(ExportFormat.JPG) },
                testTag = "export_jpg_button",
            )

            when (exportState) {
                is ExportState.Saving -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("गैलरी में सेव हो रही है...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is ExportState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column {
                                Text(
                                    text = "${exportState.format.label} गैलरी में सेव हुई! (${exportState.sizeLabel})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Pictures/AIPhotoStudio/${exportState.fileName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                }
                is ExportState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = exportState.messageHindi,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }
                is ExportState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun ExportFormatCard(
    title: String,
    desc: String,
    sizeEstimate: String,
    format: ExportFormat,
    enabled: Boolean,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (sizeEstimate.isNotEmpty()) {
                    Text(
                        text = sizeEstimate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                text = desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onDownload,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(testTag),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${format.label} डाउनलोड")
                }
                FilledTonalButton(
                    onClick = onShare,
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_photo),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroCostAuditSheet(
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "₹0 बजट और पारदर्शिता जाँच",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "कुल खर्च: ₹0 • कोई पेड API नहीं • कोई क्रेडिट कार्ड नहीं • कोई सब्सक्रिप्शन या फ्री ट्रायल नहीं • कोई डेटा सर्वर पर नहीं जाता।",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(14.dp),
                )
            }

            AuditSection(
                title = "✅ जो 100% मुफ्त और असली काम करता है (ऑन-डिवाइस)",
                iconColor = MaterialTheme.colorScheme.primary,
                items = listOf(
                    "Google ML Kit Selfie Segmentation — असली ऑफलाइन AI बैकग्राउंड हटाना",
                    "स्मार्ट रंग-पहचान बैकग्राउंड कटआउट (प्रोडक्ट/वस्तु के लिए)",
                    "नया बैकग्राउंड: पारदर्शी PNG, पासपोर्ट सफेद/नीला, ग्रेडिएंट, 4 स्टूडियो/सीनिक सीन और गैलरी फोटो",
                    "DSLR पोर्ट्रेट बोकेह ब्लर और ब्रश से किनारा सुधार",
                    "ऑटो HD सुधार (हिस्टोग्राम + अनशार्प मास्क) व कलर ग्रेडिंग",
                    "चेहरे व व्यक्ति की असली पहचान 100% सुरक्षित",
                    "पुरानी और नई फोटो की लाइव स्लाइडर तुलना",
                    "हिंदी चैट इंटरफेस (लोकल रूल-आधारित पार्सर) + बिना वॉटरमार्क JPG/PNG डाउनलोड",
                ),
            )

            AuditSection(
                title = "⚠️ जो ₹0 में संभव नहीं है (स्पष्ट सीमा)",
                iconColor = MaterialTheme.colorScheme.tertiary,
                items = listOf(
                    "AI से असली कपड़े बदलना (Virtual Try-on)",
                    "फोटो में नई 3D वस्तुएँ जनरेट करना (जैसे कार, जानवर, फूल)",
                    "बड़े ऑब्जेक्ट/व्यक्ति हटाकर पीछे की दीवार AI से बनाना (Generative Inpainting)",
                    "चेहरे का भाव, उम्र या बाल AI से बदलना",
                    "कारण: इनके लिए महँगे पेड क्लाउड GPU सर्वर लगते हैं। आपके ₹0 नियम का पालन करने के लिए इन्हें नकली नहीं दिखाया गया है।",
                ),
            )

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("समझ गया, स्टूडियो में लौटें")
            }
        }
    }
}

@Composable
private fun AuditSection(
    title: String,
    iconColor: Color,
    items: List<String>,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Info, contentDescription = null, tint = iconColor, modifier = Modifier.size(18.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            items.forEach { line ->
                Text(
                    text = "• $line",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun AddTextOverlayDialog(
    initialText: String,
    onDismiss: () -> Unit,
    onConfirm: (text: String, colorArgb: Int, hasPill: Boolean) -> Unit,
) {
    val swatches = listOf(
        0xFFFFFFFF.toInt(),
        0xFF10B981.toInt(),
        0xFFFCD34D.toInt(),
        0xFF38BDF8.toInt(),
        0xFF111827.toInt(),
    )
    var text by remember(initialText) { mutableStateOf(initialText) }
    var selectedColor by remember { mutableIntStateOf(swatches.first()) }
    var hasPill by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("फोटो पर हिंदी टेक्स्ट जोड़ें") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("अपना टेक्स्ट लिखें") },
                    placeholder = { Text("जैसे: शुभ प्रभात ✨") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    swatches.forEach { colorArgb ->
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(colorArgb))
                                .border(
                                    width = if (selectedColor == colorArgb) 3.dp else 1.dp,
                                    color = if (selectedColor == colorArgb) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape,
                                )
                                .clickable { selectedColor = colorArgb }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("बैकग्राउंड पिल बॉक्स", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = hasPill, onCheckedChange = { hasPill = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(text, selectedColor, hasPill) },
                enabled = text.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoSourcePickerSheet(
    isForBackground: Boolean,
    onDismiss: () -> Unit,
    onPickFileManager: () -> Unit,
    onPickGalleryAllApps: () -> Unit,
    onPickPhotoPicker: () -> Unit,
    onTakeCameraPhoto: () -> Unit,
    onUseSamplePhoto: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isForBackground) "बैकग्राउंड फोटो कहाँ से चुनें?" else "फोटो कहाँ से चुनें?",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "प्रीव्यू एम्युलेटर में अक्सर कोई फोटो सेव नहीं होती इसलिए गैलरी खाली दिखती है। नीचे 'फाइल मैनेजर' में बाएँ मेनू (☰) से Downloads/Pictures देखें — या तुरंत टेस्ट करने के लिए 'डेमो फोटो' चुनें।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp),
                )
            }

            if (!isForBackground && onUseSamplePhoto != null) {
                SourceOptionRow(
                    icon = Icons.Rounded.VerifiedUser,
                    title = "डेमो फोटो से तुरंत टेस्ट करें",
                    subtitle = "गैलरी खाली होने पर ऐप की एडिटिंग व डाउनलोड जाँचने के लिए",
                    isPrimary = true,
                    testTag = "source_sample_photo_button",
                    onClick = {
                        onDismiss()
                        onUseSamplePhoto()
                    },
                )
            }

            SourceOptionRow(
                icon = Icons.Rounded.FolderOpen,
                title = "फाइल मैनेजर (Files / स्टोरेज)",
                subtitle = "Downloads, Pictures, Documents, SD कार्ड आदि से चुनें",
                isPrimary = isForBackground || onUseSamplePhoto == null,
                testTag = "source_file_manager_button",
                onClick = {
                    onDismiss()
                    onPickFileManager()
                },
            )

            SourceOptionRow(
                icon = Icons.Rounded.PhotoLibrary,
                title = "गैलरी और अन्य ऐप्स",
                subtitle = "फ़ोन की गैलरी, Drive या कोई भी फाइल ऐप खोलें",
                isPrimary = false,
                testTag = "source_gallery_all_button",
                onClick = {
                    onDismiss()
                    onPickGalleryAllApps()
                },
            )

            SourceOptionRow(
                icon = Icons.Rounded.CameraAlt,
                title = "कैमरा से नई फोटो लें",
                subtitle = "तुरंत फोटो खींचकर सीधे एडिट करें",
                isPrimary = false,
                testTag = "source_camera_button",
                onClick = {
                    onDismiss()
                    onTakeCameraPhoto()
                },
            )

            SourceOptionRow(
                icon = Icons.Rounded.VerifiedUser,
                title = "सिस्टम फोटो पिकर (Google Photos)",
                subtitle = "हाल की इंडेक्स की गई फोटो के लिए",
                isPrimary = false,
                testTag = "source_photo_picker_button",
                onClick = {
                    onDismiss()
                    onPickPhotoPicker()
                },
            )
        }
    }
}

@Composable
private fun SourceOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isPrimary: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isPrimary) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        border = BorderStroke(
            width = if (isPrimary) 1.5.dp else 1.dp,
            color = if (isPrimary) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isPrimary) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isPrimary) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isPrimary) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = if (isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
