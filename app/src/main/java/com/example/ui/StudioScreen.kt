package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.BrushMode
import com.example.model.ExportFormat
import com.example.model.StudioTab
import com.example.ui.components.AdjustToolPanel
import com.example.ui.components.AddTextOverlayDialog
import android.net.Uri
import com.example.engine.BitmapUtils
import com.example.ui.components.BackgroundToolPanel
import com.example.ui.components.BrushToolPanel
import com.example.ui.components.ChatPanel
import com.example.ui.components.ExportSheet
import com.example.ui.components.PhotoCanvasCard
import com.example.ui.components.PhotoSourcePickerSheet
import com.example.ui.components.StudioTopBar
import com.example.ui.components.ZeroCostAuditSheet
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel
import kotlinx.coroutines.launch

@Composable
fun StudioScreen(
    viewModel: StudioViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    var promptText by remember { mutableStateOf("") }

    var showPhotoSourceSheet by remember { mutableStateOf(false) }
    var pickingForBackground by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val handlePickedUri: (Uri?) -> Unit = { uri ->
        if (uri != null) {
            if (pickingForBackground) {
                viewModel.setCustomBackgroundPhoto(uri)
            } else {
                viewModel.loadPhoto(uri)
            }
        }
    }

    // 1. System File Manager (SAF OpenDocument) — shows Downloads, Pictures, Documents, SD card!
    val fileManagerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> handlePickedUri(uri) }

    // 2. Classic GetContent picker — opens Gallery, Google Photos, or any third-party File Manager
    val getContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> handlePickedUri(uri) }

    // 3. Modern Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> handlePickedUri(uri) }

    // 4. Camera Capture via FileProvider (zero storage permissions needed)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            handlePickedUri(uri)
        }
        pendingCameraUri = null
    }

    val safeLaunchError: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val launchFileManager: () -> Unit = {
        runCatching {
            fileManagerLauncher.launch(arrayOf("image/*"))
        }.onFailure {
            runCatching { getContentLauncher.launch("image/*") }
                .onFailure { safeLaunchError("फाइल मैनेजर नहीं खुल सका।") }
        }
    }

    val launchGalleryAllApps: () -> Unit = {
        runCatching {
            getContentLauncher.launch("image/*")
        }.onFailure {
            safeLaunchError("गैलरी या फाइल ऐप उपलब्ध नहीं है।")
        }
    }

    val launchPhotoPicker: () -> Unit = {
        runCatching {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }.onFailure {
            launchFileManager()
        }
    }

    val launchCamera: () -> Unit = {
        val uri = BitmapUtils.createTempCameraUri(context)
        if (uri == null) {
            safeLaunchError("कैमरा के लिए अस्थायी फ़ाइल नहीं बन सकी।")
        } else {
            pendingCameraUri = uri
            runCatching {
                cameraLauncher.launch(uri)
            }.onFailure {
                pendingCameraUri = null
                safeLaunchError("इस डिवाइस पर कैमरा ऐप उपलब्ध नहीं है।")
            }
        }
    }

    val launchPhotoPick: () -> Unit = {
        pickingForBackground = false
        showPhotoSourceSheet = true
    }

    val launchBgPick: () -> Unit = {
        pickingForBackground = true
        showPhotoSourceSheet = true
    }

    val launchShare: (ExportFormat) -> Unit = { format ->
        scope.launch {
            val uri = viewModel.prepareShareUri(format)
            if (uri != null) {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = format.mimeType
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "फोटो शेयर करें"))
            }
        }
    }

    // Handle Back button gracefully when inside sub-modes / non-chat tabs
    BackHandler(
        enabled = state.brushMode != BrushMode.NONE ||
            state.isCompareMode ||
            state.activeTab != StudioTab.CHAT
    ) {
        when {
            state.brushMode != BrushMode.NONE -> viewModel.setBrushMode(BrushMode.NONE)
            state.isCompareMode -> viewModel.toggleCompareMode()
            else -> viewModel.setActiveTab(StudioTab.CHAT)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val submitCurrentPrompt: () -> Unit = {
        if (promptText.isNotBlank()) {
            viewModel.submitChatPrompt(promptText)
            promptText = ""
            focusManager.clearFocus()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudioTopBar(
                hasPhoto = state.hasPhoto,
                canUndo = state.canUndo,
                onZeroCostClick = { viewModel.openZeroCostSheet(true) },
                onUndoClick = viewModel::undoLast,
                onDownloadClick = { viewModel.openExportSheet(true) },
            )
        },
        bottomBar = {
            ChatComposerBar(
                text = promptText,
                onTextChange = { promptText = it },
                onUploadClick = launchPhotoPick,
                onSendClick = submitCurrentPrompt,
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val isWide = maxWidth >= 700.dp

            if (isWide) {
                // Tablet / Foldable / Landscape Canonical Split Studio Layout
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PhotoCanvasCard(
                        originalBitmap = state.originalBitmap,
                        previewBitmap = state.previewBitmap,
                        isProcessing = state.isLoadingPhoto || state.isSegmenting || state.isRendering,
                        processingLabel = state.processingLabelHindi,
                        isCompareMode = state.isCompareMode,
                        compareFraction = state.compareFraction,
                        brushMode = state.brushMode,
                        brushSizeFraction = state.brushSizeFraction,
                        hasEdits = state.hasEdits,
                        hasTextOverlays = state.overlays.isNotEmpty(),
                        onUploadClick = launchPhotoPick,
                        onToggleCompare = viewModel::toggleCompareMode,
                        onCompareFractionChange = viewModel::setCompareFraction,
                        onBrushStroke = viewModel::applyBrushStroke,
                        onMoveTextOverlay = viewModel::moveLastTextOverlay,
                        onResetClick = viewModel::resetAllEdits,
                        onQuickDownloadClick = { viewModel.openExportSheet(true) },
                        modifier = Modifier
                            .weight(1.1f)
                            .fillMaxHeight(),
                    )

                    StudioInteractionPane(
                        state = state,
                        viewModel = viewModel,
                        onPickCustomBg = launchBgPick,
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                // Mobile Vertical Layout: Photo Studio Preview Top + Tabs & Chat/Tools Bottom
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PhotoCanvasCard(
                        originalBitmap = state.originalBitmap,
                        previewBitmap = state.previewBitmap,
                        isProcessing = state.isLoadingPhoto || state.isSegmenting || state.isRendering,
                        processingLabel = state.processingLabelHindi,
                        isCompareMode = state.isCompareMode,
                        compareFraction = state.compareFraction,
                        brushMode = state.brushMode,
                        brushSizeFraction = state.brushSizeFraction,
                        hasEdits = state.hasEdits,
                        hasTextOverlays = state.overlays.isNotEmpty(),
                        onUploadClick = launchPhotoPick,
                        onToggleCompare = viewModel::toggleCompareMode,
                        onCompareFractionChange = viewModel::setCompareFraction,
                        onBrushStroke = viewModel::applyBrushStroke,
                        onMoveTextOverlay = viewModel::moveLastTextOverlay,
                        onResetClick = viewModel::resetAllEdits,
                        onQuickDownloadClick = { viewModel.openExportSheet(true) },
                        modifier = Modifier
                            .weight(if (state.hasPhoto) 0.56f else 0.48f)
                            .fillMaxWidth(),
                    )

                    StudioInteractionPane(
                        state = state,
                        viewModel = viewModel,
                        onPickCustomBg = launchBgPick,
                        modifier = Modifier
                            .weight(if (state.hasPhoto) 0.44f else 0.52f)
                            .fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (state.showExportSheet) {
        ExportSheet(
            previewBitmap = state.previewBitmap,
            exportState = state.exportState,
            onDismiss = { viewModel.openExportSheet(false) },
            onExport = { fmt -> viewModel.exportPhoto(fmt) },
            onShare = launchShare,
        )
    }

    if (state.showZeroCostSheet) {
        ZeroCostAuditSheet(
            onDismiss = { viewModel.openZeroCostSheet(false) },
        )
    }

    if (state.showAddTextDialog) {
        AddTextOverlayDialog(
            initialText = state.pendingTextDraft,
            onDismiss = { viewModel.openAddTextDialog(false) },
            onConfirm = { text, colorArgb, hasPill ->
                viewModel.addTextOverlay(text, colorArgb, hasPill)
            },
        )
    }

    if (showPhotoSourceSheet) {
        PhotoSourcePickerSheet(
            isForBackground = pickingForBackground,
            onDismiss = { showPhotoSourceSheet = false },
            onPickFileManager = launchFileManager,
            onPickGalleryAllApps = launchGalleryAllApps,
            onPickPhotoPicker = launchPhotoPicker,
            onTakeCameraPhoto = launchCamera,
            onUseSamplePhoto = {
                viewModel.loadSampleDrawablePhoto(R.drawable.img_bg_nature_golden)
            },
        )
    }
}

@Composable
private fun StudioInteractionPane(
    state: StudioUiState,
    viewModel: StudioViewModel,
    onPickCustomBg: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            StudioTabBar(
                activeTab = state.activeTab,
                onSelectTab = viewModel::setActiveTab,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )

            Crossfade(
                targetState = state.activeTab,
                label = "studio_tab_crossfade",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { tab ->
                when (tab) {
                    StudioTab.CHAT -> ChatPanel(
                        messages = state.messages,
                        onQuickAction = { cmd -> viewModel.submitChatPrompt(cmd) },
                    )
                    StudioTab.BACKGROUND -> BackgroundToolPanel(
                        selected = state.background,
                        hasMask = state.hasMask,
                        adjustments = state.adjustments,
                        onSelectBackground = { opt -> viewModel.selectBackground(opt, addChatFeedback = false) },
                        onPickCustomBg = onPickCustomBg,
                        onAdjustmentsChange = viewModel::updateAdjustments,
                    )
                    StudioTab.ADJUST -> AdjustToolPanel(
                        selectedFilter = state.filter,
                        adjustments = state.adjustments,
                        onSelectFilter = viewModel::applyFilterPreset,
                        onAdjustmentsChange = viewModel::updateAdjustments,
                        onStartAdjustDrag = viewModel::commitAdjustmentUndoSnapshot,
                    )
                    StudioTab.BRUSH -> BrushToolPanel(
                        brushMode = state.brushMode,
                        brushSizeFraction = state.brushSizeFraction,
                        overlayCount = state.overlays.size,
                        onSelectMode = viewModel::setBrushMode,
                        onBrushSizeChange = viewModel::setBrushSize,
                        onResetMask = viewModel::resetMaskEdits,
                        onOpenAddText = { viewModel.openAddTextDialog(true) },
                        onDeleteLastText = viewModel::removeLastTextOverlay,
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioTabBar(
    activeTab: StudioTab,
    onSelectTab: (StudioTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StudioTab.entries.forEach { tab ->
            val isSelected = tab == activeTab
            val icon = when (tab) {
                StudioTab.CHAT -> Icons.Rounded.ChatBubbleOutline
                StudioTab.BACKGROUND -> Icons.Rounded.Layers
                StudioTab.ADJUST -> Icons.Rounded.Tune
                StudioTab.BRUSH -> Icons.Rounded.Brush
            }
            Surface(
                onClick = { onSelectTab(tab) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_${tab.name.lowercase()}"),
            ) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = tab.labelHindi,
                        tint = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = tab.labelHindi,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    onUploadClick: () -> Unit,
    onSendClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Gallery Upload Button (48dp touch target)
                Surface(
                    onClick = onUploadClick,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.testTag("composer_upload_button"),
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = stringResource(R.string.cd_upload_photo),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // ChatGPT-style Hindi Prompt Field
                OutlinedTextField(
                    value = text,
                    onValueChange = onTextChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.chat_input_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    singleLine = true,
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSendClick() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                )

                // Send Action Button (48dp touch target)
                val canSend = text.isNotBlank()
                Surface(
                    onClick = onSendClick,
                    enabled = canSend,
                    shape = CircleShape,
                    color = if (canSend) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.testTag("chat_send_button"),
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                            tint = if (canSend) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
