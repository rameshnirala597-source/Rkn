package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.engine.BackgroundSegmenter
import com.example.engine.BitmapUtils
import com.example.engine.HindiCommandParser
import com.example.engine.ParsedStudioCommand
import com.example.engine.PhotoCompositor
import com.example.engine.PhotoExporter
import com.example.model.AdjustmentParams
import com.example.model.BackgroundOption
import com.example.model.BrushMode
import com.example.model.ChatMessage
import com.example.model.ColorFilterPreset
import com.example.model.EditSnapshot
import com.example.model.ExportFormat
import com.example.model.ExportState
import com.example.model.MessageBadge
import com.example.model.MessageSender
import com.example.model.QuickActionChip
import com.example.model.StudioTab
import com.example.model.TextOverlayItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.sqrt

data class StudioUiState(
    val originalBitmap: Bitmap? = null,
    val previewBitmap: Bitmap? = null,
    val isLoadingPhoto: Boolean = false,
    val isSegmenting: Boolean = false,
    val isRendering: Boolean = false,
    val processingLabelHindi: String = "",
    val hasMask: Boolean = false,
    val usedChromaFallback: Boolean = false,
    val background: BackgroundOption = BackgroundOption.Original,
    val filter: ColorFilterPreset = ColorFilterPreset.NONE,
    val adjustments: AdjustmentParams = AdjustmentParams(),
    val overlays: List<TextOverlayItem> = emptyList(),
    val activeTab: StudioTab = StudioTab.CHAT,
    val brushMode: BrushMode = BrushMode.NONE,
    val brushSizeFraction: Float = 0.055f,
    val isCompareMode: Boolean = false,
    val compareFraction: Float = 0.5f,
    val canUndo: Boolean = false,
    val showExportSheet: Boolean = false,
    val showZeroCostSheet: Boolean = false,
    val showAddTextDialog: Boolean = false,
    val pendingTextDraft: String = "",
    val exportState: ExportState = ExportState.Idle,
    val snackbarMessage: String? = null,
    val messages: List<ChatMessage> = defaultWelcomeMessages(),
) {
    val hasPhoto: Boolean get() = originalBitmap != null
    val hasEdits: Boolean
        get() = background !is BackgroundOption.Original ||
            filter != ColorFilterPreset.NONE ||
            overlays.isNotEmpty() ||
            adjustments.brightness != 0f ||
            adjustments.contrast != 1f ||
            adjustments.saturation != 1f ||
            adjustments.warmth != 0f ||
            adjustments.sharpness != 0f
}

private fun defaultWelcomeMessages(): List<ChatMessage> = listOf(
    ChatMessage(
        sender = MessageSender.ASSISTANT,
        badge = MessageBadge.ZERO_COST_AUDIT,
        text = "नमस्ते! मैं AI Photo Studio ZERO COST हूँ।\n" +
            "आपका कुल बजट: ₹0 • कोई पेड API नहीं • सब कुछ आपके फोन पर ऑफलाइन।\n\n" +
            "शुरू करने के लिए नीचे ⊕ बटन से गैलरी की फोटो अपलोड करें, फिर हिंदी में बताएं क्या एडिट करना है।",
        quickActions = listOf(
            QuickActionChip("₹0 तकनीकी जाँच", "क्या मुफ्त है"),
            QuickActionChip("बैकग्राउंड हटाओ", "बैकग्राउंड हटाओ"),
            QuickActionChip("HD सुधार", "क्वालिटी बढ़ाओ"),
        ),
    )
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val segmenter = BackgroundSegmenter()
    private val compositor = PhotoCompositor(appContext)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var baseMask: FloatArray? = null
    private var manualMaskDelta: FloatArray? = null
    private var healLayerBitmap: Bitmap? = null
    private var maskW = 0
    private var maskH = 0

    private val undoStack = ArrayDeque<EditSnapshot>()
    private val bitmapMutex = Mutex()
    private var renderJob: Job? = null

    fun setActiveTab(tab: StudioTab) {
        _uiState.update { state ->
            state.copy(
                activeTab = tab,
                brushMode = if (tab == StudioTab.BRUSH) state.brushMode else BrushMode.NONE,
            )
        }
    }

    fun setBrushMode(mode: BrushMode) {
        viewModelScope.launch {
            if ((mode == BrushMode.ERASE_BG || mode == BrushMode.RESTORE_FG) && !ensureMaskReady(silent = true)) {
                return@launch
            }
            _uiState.update {
                it.copy(
                    brushMode = mode,
                    isCompareMode = if (mode != BrushMode.NONE) false else it.isCompareMode,
                )
            }
        }
    }

    fun setBrushSize(fraction: Float) {
        _uiState.update { it.copy(brushSizeFraction = fraction.coerceIn(0.02f, 0.14f)) }
    }

    fun toggleCompareMode() {
        _uiState.update {
            if (!it.hasPhoto) it
            else it.copy(
                isCompareMode = !it.isCompareMode,
                brushMode = BrushMode.NONE,
            )
        }
    }

    fun setCompareFraction(fraction: Float) {
        _uiState.update { it.copy(compareFraction = fraction.coerceIn(0.05f, 0.95f)) }
    }

    fun openExportSheet(open: Boolean) {
        _uiState.update {
            it.copy(
                showExportSheet = open,
                exportState = if (open) ExportState.Idle else it.exportState,
            )
        }
    }

    fun openZeroCostSheet(open: Boolean) {
        _uiState.update { it.copy(showZeroCostSheet = open) }
    }

    fun openAddTextDialog(open: Boolean, initialDraft: String = "") {
        _uiState.update {
            it.copy(
                showAddTextDialog = open,
                pendingTextDraft = if (open) initialDraft else "",
            )
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun loadPhoto(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingPhoto = true,
                    processingLabelHindi = "फोटो लोड हो रही है...",
                )
            }
            val bitmap = BitmapUtils.loadSafeBitmap(appContext, uri, maxDimension = 1200)
            if (bitmap == null) {
                _uiState.update {
                    it.copy(
                        isLoadingPhoto = false,
                        processingLabelHindi = "",
                        snackbarMessage = "यह फ़ाइल लोड नहीं हो सकी। कृपया JPG, PNG या WebP फोटो चुनें।",
                        messages = it.messages + ChatMessage(
                            sender = MessageSender.ASSISTANT,
                            badge = MessageBadge.HONEST_LIMIT,
                            text = "चुनी गई फ़ाइल से फोटो नहीं पढ़ी जा सकी (यह सपोर्टेड इमेज फ़ॉर्मेट नहीं है या फ़ाइल खाली/लोकल नहीं है)। कृपया दूसरी JPG/PNG फोटो चुनें या नीचे 'डेमो फोटो से टेस्ट करें' टैप करें।",
                        ),
                    )
                }
                return@launch
            }

            applyLoadedBitmap(bitmap, sourceLabel = "फोटो अपलोड हो गई (${bitmap.width}×${bitmap.height})!")
        }
    }

    fun loadSampleDrawablePhoto(@androidx.annotation.DrawableRes resId: Int) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingPhoto = true,
                    processingLabelHindi = "डेमो फोटो लोड हो रही है...",
                )
            }
            val bitmap = withContext(Dispatchers.IO) {
                val decoded = android.graphics.BitmapFactory.decodeResource(appContext.resources, resId)
                if (decoded == null) null
                else {
                    val maxDim = 1080
                    val largest = max(decoded.width, decoded.height)
                    if (largest > maxDim) {
                        val scale = maxDim.toFloat() / largest.toFloat()
                        android.graphics.Bitmap.createScaledBitmap(
                            decoded,
                            max(1, (decoded.width * scale).toInt()),
                            max(1, (decoded.height * scale).toInt()),
                            true,
                        )
                    } else if (decoded.config != Bitmap.Config.ARGB_8888) {
                        decoded.copy(Bitmap.Config.ARGB_8888, false)
                    } else decoded
                }
            }
            if (bitmap == null) {
                _uiState.update {
                    it.copy(
                        isLoadingPhoto = false,
                        processingLabelHindi = "",
                        snackbarMessage = "डेमो फोटो लोड नहीं हो सकी।",
                    )
                }
                return@launch
            }
            applyLoadedBitmap(
                bitmap,
                sourceLabel = "डेमो फोटो लोड हो गई (${bitmap.width}×${bitmap.height})! अब आप फ़िल्टर, HD सुधार, ब्रश, टेक्स्ट, तुलना और PNG/JPG डाउनलोड तुरंत टेस्ट कर सकते हैं।",
            )
        }
    }

    private suspend fun applyLoadedBitmap(bitmap: Bitmap, sourceLabel: String) {
        // Cancel any in-flight render of the previous photo before resetting caches
        renderJob?.cancel()
        renderJob = null
        bitmapMutex.withLock {
            compositor.clearCaches()
            baseMask = null
            manualMaskDelta = null
            healLayerBitmap = null
        }
        undoStack.clear()

        _uiState.update {
            it.copy(
                originalBitmap = bitmap,
                previewBitmap = bitmap,
                isLoadingPhoto = false,
                processingLabelHindi = "",
                hasMask = false,
                usedChromaFallback = false,
                background = BackgroundOption.Original,
                filter = ColorFilterPreset.NONE,
                adjustments = AdjustmentParams(),
                overlays = emptyList(),
                brushMode = BrushMode.NONE,
                isCompareMode = false,
                canUndo = false,
                messages = it.messages + ChatMessage(
                    sender = MessageSender.ASSISTANT,
                    badge = MessageBadge.REAL_LOCAL,
                    text = "$sourceLabel\nअब आप एक टैप में एडिट कर सकते हैं या हिंदी में आदेश दे सकते हैं।",
                    quickActions = listOf(
                        QuickActionChip("HD सुधार", "क्वालिटी बढ़ाओ"),
                        QuickActionChip("गोल्डन आवर", "गोल्डन आवर"),
                        QuickActionChip("तुलना करें", "तुलना करो"),
                        QuickActionChip("डाउनलोड करें", "डाउनलोड करो"),
                    ),
                ),
            )
        }
    }

    fun selectBackground(option: BackgroundOption, addChatFeedback: Boolean = false) {
        val state = _uiState.value
        val orig = state.originalBitmap ?: run {
            _uiState.update { it.copy(snackbarMessage = "पहले गैलरी से कोई फोटो चुनें।") }
            return
        }

        viewModelScope.launch {
            pushUndoSnapshot()
            if (option.requiresMask) {
                val ready = ensureMaskReady(silent = false)
                if (!ready) return@launch
            }
            _uiState.update {
                it.copy(
                    background = option,
                    isCompareMode = false,
                )
            }
            scheduleRender(debounceMs = 0L)

            if (addChatFeedback) {
                val fallbackNote = if (_uiState.value.usedChromaFallback && option.requiresMask) {
                    "\n(नोट: फोटो में इंसान का चेहरा स्पष्ट नहीं मिला, इसलिए स्मार्ट रंग-पहचान से बैकग्राउंड अलग किया गया। बारीकी के लिए 'ब्रश/टेक्स्ट' टैब इस्तेमाल करें।)"
                } else ""
                appendAssistant(
                    text = "बैकग्राउंड बदलकर '${option.labelHindi}' कर दिया गया है (${orig.width}×${orig.height})।$fallbackNote",
                    badge = MessageBadge.REAL_LOCAL,
                    chips = listOf(
                        QuickActionChip("तुलना करें", "तुलना करो"),
                        QuickActionChip("किनारे सुधारें", "ब्रश से मिटाओ"),
                        QuickActionChip("डाउनलोड करें", "डाउनलोड करो"),
                    ),
                )
            }
        }
    }

    fun setCustomBackgroundPhoto(uri: Uri) {
        selectBackground(BackgroundOption.CustomPhoto(uri), addChatFeedback = true)
    }

    fun applyFilterPreset(preset: ColorFilterPreset) {
        if (!_uiState.value.hasPhoto) {
            _uiState.update { it.copy(snackbarMessage = "पहले गैलरी से कोई फोटो चुनें।") }
            return
        }
        pushUndoSnapshot()
        _uiState.update { state ->
            val currentAdj = state.adjustments
            val updatedAdj = if (preset == ColorFilterPreset.AUTO_ENHANCE) {
                val orig = state.originalBitmap
                val (autoB, autoC) = orig?.let { BitmapUtils.computeAutoEnhance(it) } ?: (8f to 1.14f)
                currentAdj.copy(
                    brightness = autoB,
                    contrast = autoC,
                    saturation = 1.14f,
                    warmth = 3f,
                    sharpness = 0.55f,
                )
            } else {
                currentAdj.copy(
                    brightness = preset.brightness,
                    contrast = preset.contrast,
                    saturation = preset.saturation,
                    warmth = preset.warmth,
                    sharpness = preset.sharpness,
                )
            }
            state.copy(
                filter = preset,
                adjustments = updatedAdj,
            )
        }
        scheduleRender(debounceMs = 0L)
    }

    fun updateAdjustments(transform: (AdjustmentParams) -> AdjustmentParams) {
        if (!_uiState.value.hasPhoto) return
        _uiState.update { it.copy(adjustments = transform(it.adjustments)) }
        scheduleRender(debounceMs = 60L)
    }

    fun commitAdjustmentUndoSnapshot() {
        pushUndoSnapshot()
    }

    fun resetMaskEdits() {
        viewModelScope.launch {
            renderJob?.cancel()
            var didReset = false
            bitmapMutex.withLock {
                if (manualMaskDelta != null) {
                    manualMaskDelta?.fill(0f)
                    didReset = true
                }
                if (healLayerBitmap != null) {
                    healLayerBitmap = null
                    didReset = true
                }
            }
            if (didReset) {
                scheduleRender(debounceMs = 0L)
                _uiState.update { it.copy(snackbarMessage = "ब्रश सुधार रीसेट कर दिया गया।") }
            }
        }
    }

    fun addTextOverlay(text: String, colorArgb: Int, hasPillBackground: Boolean) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        pushUndoSnapshot()
        val item = TextOverlayItem(
            text = clean,
            colorArgb = colorArgb,
            hasPillBackground = hasPillBackground,
            yFraction = (0.80f - (_uiState.value.overlays.size * 0.12f)).coerceIn(0.2f, 0.85f),
        )
        _uiState.update {
            it.copy(
                overlays = it.overlays + item,
                showAddTextDialog = false,
                pendingTextDraft = "",
            )
        }
        scheduleRender(debounceMs = 0L)
    }

    fun removeLastTextOverlay() {
        if (_uiState.value.overlays.isEmpty()) return
        pushUndoSnapshot()
        _uiState.update { it.copy(overlays = it.overlays.dropLast(1)) }
        scheduleRender(debounceMs = 0L)
    }

    fun moveLastTextOverlay(nx: Float, ny: Float) {
        val current = _uiState.value.overlays
        if (current.isEmpty()) return
        val updated = current.toMutableList()
        val last = updated.last()
        updated[updated.lastIndex] = last.copy(
            xFraction = nx.coerceIn(0.12f, 0.88f),
            yFraction = ny.coerceIn(0.10f, 0.90f),
        )
        _uiState.update { it.copy(overlays = updated) }
        scheduleRender(debounceMs = 30L)
    }

    fun applyBrushStroke(nx: Float, ny: Float) {
        val state = _uiState.value
        val orig = state.originalBitmap ?: return
        val mode = state.brushMode
        if (mode == BrushMode.NONE) return

        viewModelScope.launch(Dispatchers.Default) {
            val w = orig.width
            val h = orig.height
            val cx = nx.coerceIn(0f, 1f) * w
            val cy = ny.coerceIn(0f, 1f) * h
            val radiusPx = max(w, h) * state.brushSizeFraction

            var switchToTransparent = false
            bitmapMutex.withLock {
                when (mode) {
                    BrushMode.ERASE_BG, BrushMode.RESTORE_FG -> {
                        val delta = manualMaskDelta ?: FloatArray(w * h).also { manualMaskDelta = it }
                        val sign = if (mode == BrushMode.ERASE_BG) -1f else 1f
                        val rInt = radiusPx.toInt().coerceAtLeast(4)
                        val x0 = (cx.toInt() - rInt).coerceIn(0, w - 1)
                        val x1 = (cx.toInt() + rInt).coerceIn(0, w - 1)
                        val y0 = (cy.toInt() - rInt).coerceIn(0, h - 1)
                        val y1 = (cy.toInt() + rInt).coerceIn(0, h - 1)
                        for (y in y0..y1) {
                            val dy = y - cy
                            val row = y * w
                            for (x in x0..x1) {
                                val dx = x - cx
                                val dist = sqrt(dx * dx + dy * dy)
                                if (dist <= radiusPx) {
                                    val falloff = (1f - dist / radiusPx).coerceIn(0f, 1f)
                                    val idx = row + x
                                    delta[idx] = (delta[idx] + sign * falloff * 0.65f).coerceIn(-1f, 1f)
                                }
                            }
                        }
                        if (state.background is BackgroundOption.Original && mode == BrushMode.ERASE_BG) {
                            switchToTransparent = true
                        }
                    }
                    BrushMode.HEAL_BLUR -> {
                        val working = healLayerBitmap ?: orig.copy(Bitmap.Config.ARGB_8888, true).also {
                            healLayerBitmap = it
                        }
                        BitmapUtils.applyHealStamp(
                            base = working,
                            target = working,
                            cx = cx,
                            cy = cy,
                            radiusPx = radiusPx,
                        )
                    }
                    BrushMode.NONE -> return@withLock
                }
            }
            if (switchToTransparent) {
                _uiState.update { it.copy(background = BackgroundOption.Transparent) }
            }
            scheduleRender(debounceMs = 20L)
        }
    }

    fun undoLast() {
        if (undoStack.isEmpty()) return
        val prev = undoStack.removeLast()
        _uiState.update {
            it.copy(
                background = prev.background,
                filter = prev.filter,
                adjustments = prev.adjustments,
                overlays = prev.overlays,
                canUndo = undoStack.isNotEmpty(),
            )
        }
        scheduleRender(debounceMs = 0L)
    }

    fun resetAllEdits() {
        if (!_uiState.value.hasPhoto) return
        pushUndoSnapshot()
        viewModelScope.launch {
            renderJob?.cancel()
            bitmapMutex.withLock {
                manualMaskDelta?.fill(0f)
                healLayerBitmap = null
            }
            _uiState.update {
                it.copy(
                    background = BackgroundOption.Original,
                    filter = ColorFilterPreset.NONE,
                    adjustments = AdjustmentParams(),
                    overlays = emptyList(),
                    brushMode = BrushMode.NONE,
                    isCompareMode = false,
                )
            }
            scheduleRender(debounceMs = 0L)
        }
    }

    fun submitChatPrompt(rawText: String) {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return

        _uiState.update {
            it.copy(
                messages = it.messages + ChatMessage(sender = MessageSender.USER, text = trimmed)
            )
        }

        val parsed = HindiCommandParser.parse(trimmed)
        val hasPhoto = _uiState.value.hasPhoto

        when (parsed) {
            is ParsedStudioCommand.ZeroCostAudit -> {
                appendAssistant(parsed.replyHindi, MessageBadge.ZERO_COST_AUDIT)
            }
            is ParsedStudioCommand.HonestLimitNotice -> {
                appendAssistant(parsed.replyHindi, MessageBadge.HONEST_LIMIT, parsed.chips)
            }
            is ParsedStudioCommand.HelpReply -> {
                appendAssistant(parsed.replyHindi, MessageBadge.REAL_LOCAL, parsed.chips)
            }
            is ParsedStudioCommand.RemoveBackgroundTransparent -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    selectBackground(BackgroundOption.Transparent, addChatFeedback = true)
                }
            }
            is ParsedStudioCommand.ApplyBackground -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    viewModelScope.launch {
                        pushUndoSnapshot()
                        if (parsed.option.requiresMask && !ensureMaskReady(silent = false)) return@launch
                        _uiState.update { it.copy(background = parsed.option, isCompareMode = false) }
                        scheduleRender(0L)
                        val note = if (_uiState.value.usedChromaFallback && parsed.option.requiresMask) {
                            "\n(नोट: चेहरा स्पष्ट न मिलने से स्मार्ट रंग-पहचान बैकग्राउंड रिमूवल उपयोग हुआ।)"
                        } else ""
                        appendAssistant(
                            text = parsed.replyHindi + note,
                            badge = MessageBadge.REAL_LOCAL,
                            chips = listOf(
                                QuickActionChip("तुलना करें", "तुलना करो"),
                                QuickActionChip("PNG डाउनलोड", "PNG डाउनलोड करो"),
                            ),
                        )
                    }
                }
            }
            is ParsedStudioCommand.ApplyFilter -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    applyFilterPreset(parsed.preset)
                    appendAssistant(
                        text = parsed.replyHindi,
                        badge = MessageBadge.REAL_LOCAL,
                        chips = listOf(
                            QuickActionChip("तुलना करें", "तुलना करो"),
                            QuickActionChip("बैकग्राउंड हटाओ", "बैकग्राउंड हटाओ"),
                        ),
                    )
                }
            }
            is ParsedStudioCommand.AutoEnhance -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    applyFilterPreset(ColorFilterPreset.AUTO_ENHANCE)
                    appendAssistant(
                        text = "ऑन-डिवाइस हिस्टोग्राम विश्लेषण और अनशार्प मास्क से फोटो की गुणवत्ता, चमक और क्लैरिटी बेहतर कर दी गई है। चेहरे की पहचान 100% सुरक्षित है।",
                        badge = MessageBadge.REAL_LOCAL,
                        chips = listOf(
                            QuickActionChip("तुलना करें", "तुलना करो"),
                            QuickActionChip("डाउनलोड करें", "डाउनलोड करो"),
                        ),
                    )
                }
            }
            is ParsedStudioCommand.AdjustTone -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    pushUndoSnapshot()
                    _uiState.update { st ->
                        val a = st.adjustments
                        st.copy(
                            adjustments = a.copy(
                                brightness = (a.brightness + parsed.brightnessDelta).coerceIn(-60f, 60f),
                                contrast = (a.contrast + parsed.contrastDelta).coerceIn(0.6f, 1.6f),
                                saturation = (a.saturation + parsed.saturationDelta).coerceIn(0f, 2f),
                                warmth = (a.warmth + parsed.warmthDelta).coerceIn(-40f, 40f),
                                sharpness = (a.sharpness + parsed.sharpnessDelta).coerceIn(0f, 1f),
                            )
                        )
                    }
                    scheduleRender(0L)
                    appendAssistant(parsed.replyHindi, MessageBadge.REAL_LOCAL)
                }
            }
            is ParsedStudioCommand.ToggleCompare -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    toggleCompareMode()
                    appendAssistant("पुरानी और नई फोटो की तुलना स्लाइडर चालू है — बीच की लाइन को दाएँ-बाएँ खींचकर अंतर देखें!", MessageBadge.REAL_LOCAL)
                }
            }
            is ParsedStudioCommand.UndoLast -> {
                if (undoStack.isEmpty()) {
                    appendAssistant("वापस लेने के लिए अभी कोई पिछला बदलाव नहीं है।", MessageBadge.NONE)
                } else {
                    undoLast()
                    appendAssistant("पिछला बदलाव वापस ले लिया गया है।", MessageBadge.REAL_LOCAL)
                }
            }
            is ParsedStudioCommand.ResetAll -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    resetAllEdits()
                    appendAssistant("फोटो को असली (Original) स्थिति में रीसेट कर दिया गया है।", MessageBadge.REAL_LOCAL)
                }
            }
            is ParsedStudioCommand.ExportPhoto -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else if (parsed.format != null) {
                    exportPhoto(parsed.format)
                } else {
                    openExportSheet(true)
                    appendAssistant("PNG या JPG फॉर्मेट चुनकर अपनी फोटो गैलरी में सेव करें।", MessageBadge.REAL_LOCAL)
                }
            }
            is ParsedStudioCommand.OpenBrushMode -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    _uiState.update { it.copy(activeTab = StudioTab.BRUSH) }
                    setBrushMode(parsed.mode)
                    appendAssistant(parsed.replyHindi, MessageBadge.HONEST_LIMIT)
                }
            }
            is ParsedStudioCommand.OpenAddText -> {
                if (!hasPhoto) {
                    promptToUploadFirst()
                } else {
                    val draft = parsed.suggestedText.orEmpty()
                    if (draft.isNotBlank()) {
                        addTextOverlay(draft, 0xFFFFFFFF.toInt(), hasPillBackground = true)
                        appendAssistant("फोटो पर \"$draft\" टेक्स्ट जोड़ दिया गया है। आप इसे उँगली से खींचकर सही जगह रख सकते हैं!", MessageBadge.REAL_LOCAL)
                    } else {
                        openAddTextDialog(true)
                        appendAssistant("अपना टेक्स्ट लिखें और फोटो पर जोड़ें।", MessageBadge.REAL_LOCAL)
                    }
                }
            }
        }
    }

    fun exportPhoto(format: ExportFormat) {
        val state = _uiState.value
        val orig = state.originalBitmap ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(exportState = ExportState.Saving, showExportSheet = true) }
            // Render fresh full result under mutex to prevent race with active brush strokes
            val bmp = bitmapMutex.withLock {
                compositor.composite(
                    original = orig,
                    baseMask = baseMask,
                    manualMaskDelta = manualMaskDelta,
                    healLayer = healLayerBitmap,
                    background = state.background,
                    filter = state.filter,
                    adjustments = state.adjustments,
                    overlays = state.overlays,
                )
            }
            val result = PhotoExporter.saveToGallery(appContext, bmp, format)
            result.onSuccess { exported ->
                val sizeLabel = BitmapUtils.formatBytes(exported.bytesCount)
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Success(
                            fileName = exported.fileName,
                            sizeLabel = sizeLabel,
                            format = format,
                        ),
                        snackbarMessage = "${format.label} फ़ाइल सेव हो गई ($sizeLabel) • Pictures/AIPhotoStudio",
                    )
                }
                appendAssistant(
                    text = "${format.label} फोटो सफलतापूर्वक गैलरी में सेव हो गई!\nफ़ाइल: ${exported.fileName}\nसाइज़: $sizeLabel",
                    badge = MessageBadge.REAL_LOCAL,
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        exportState = ExportState.Error(err.localizedMessage ?: "सेव नहीं हो सका"),
                    )
                }
            }
        }
    }

    suspend fun prepareShareUri(format: ExportFormat): Uri? {
        val state = _uiState.value
        val bmp = state.previewBitmap ?: state.originalBitmap ?: return null
        return PhotoExporter.createShareUri(appContext, bmp, format)
    }

    private suspend fun ensureMaskReady(silent: Boolean): Boolean {
        val orig = _uiState.value.originalBitmap ?: return false
        if (baseMask != null && maskW == orig.width && maskH == orig.height) return true

        _uiState.update {
            it.copy(
                isSegmenting = true,
                processingLabelHindi = "ऑन-डिवाइस ML Kit AI बैकग्राउंड पहचान रहा है...",
            )
        }
        val seg = segmenter.segment(orig)
        baseMask = seg.mask
        maskW = seg.width
        maskH = seg.height
        manualMaskDelta = FloatArray(seg.width * seg.height)

        _uiState.update {
            it.copy(
                isSegmenting = false,
                processingLabelHindi = "",
                hasMask = true,
                usedChromaFallback = seg.usedColorKeyFallback,
            )
        }
        if (!silent && seg.usedColorKeyFallback) {
            _uiState.update {
                it.copy(snackbarMessage = "चेहरा न मिलने के कारण स्मार्ट रंग-पहचान बैकग्राउंड कटआउट उपयोग हुआ।")
            }
        }
        return true
    }

    private fun scheduleRender(debounceMs: Long) {
        renderJob?.cancel()
        renderJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            val state = _uiState.value
            val orig = state.originalBitmap ?: return@launch
            _uiState.update { it.copy(isRendering = true) }
            val result = withContext(Dispatchers.Default) {
                bitmapMutex.withLock {
                    compositor.composite(
                        original = orig,
                        baseMask = baseMask,
                        manualMaskDelta = manualMaskDelta,
                        healLayer = healLayerBitmap,
                        background = state.background,
                        filter = state.filter,
                        adjustments = state.adjustments,
                        overlays = state.overlays,
                    )
                }
            }
            _uiState.update {
                it.copy(
                    previewBitmap = result,
                    isRendering = false,
                )
            }
        }
    }

    private fun pushUndoSnapshot() {
        val s = _uiState.value
        undoStack.addLast(
            EditSnapshot(
                background = s.background,
                filter = s.filter,
                adjustments = s.adjustments,
                overlays = s.overlays,
            )
        )
        if (undoStack.size > 15) undoStack.removeFirst()
        _uiState.update { it.copy(canUndo = undoStack.isNotEmpty()) }
    }

    private fun promptToUploadFirst() {
        appendAssistant(
            text = "पहले नीचे ⊕ बटन से अपनी मोबाइल गैलरी की कोई फोटो अपलोड करें — फिर मैं तुरंत उस पर यह एडिट लागू कर दूँगा!",
            badge = MessageBadge.NONE,
        )
    }

    private fun appendAssistant(
        text: String,
        badge: MessageBadge,
        chips: List<QuickActionChip> = emptyList(),
    ) {
        _uiState.update {
            it.copy(
                messages = it.messages + ChatMessage(
                    sender = MessageSender.ASSISTANT,
                    text = text,
                    badge = badge,
                    quickActions = chips,
                )
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        renderJob?.cancel()
        segmenter.close()
        compositor.clearCaches()
        healLayerBitmap = null
    }
}
