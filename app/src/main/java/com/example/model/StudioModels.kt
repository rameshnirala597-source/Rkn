package com.example.model

import android.net.Uri
import androidx.annotation.DrawableRes
import com.example.R
import java.util.UUID

enum class StudioTab(val labelHindi: String) {
    CHAT("चैट AI"),
    BACKGROUND("बैकग्राउंड"),
    ADJUST("गुणवत्ता"),
    BRUSH("ब्रश/टेक्स्ट"),
}

enum class BrushMode(val labelHindi: String, val hintHindi: String) {
    NONE("सामान्य", "फोटो को स्लाइड या तुलना करने के लिए सामान्य मोड"),
    ERASE_BG("बैकग्राउंड मिटाएं", "जहाँ उँगली चलाएंगे वहाँ बैकग्राउंड पारदर्शी/बदल जाएगा"),
    RESTORE_FG("हिस्सा वापस लाएं", "अगर व्यक्ति या कपड़े का कोई हिस्सा कट गया हो तो वापस लाएं"),
    HEAL_BLUR("धब्बा धुंधला करें", "छोटे दाग, वायर या अनचाही चीज़ को हल्का धुंधला करके छुपाएं"),
}

enum class ColorFilterPreset(
    val labelHindi: String,
    val emoji: String,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val sharpness: Float = 0f,
    val isGrayscale: Boolean = false,
) {
    NONE("असली", "◎", 0f, 1f, 1f, 0f, 0f),
    AUTO_ENHANCE("HD सुधार", "✦", 8f, 1.14f, 1.15f, 4f, 0.55f),
    GOLDEN_HOUR("गोल्डन आवर", "☀", 6f, 1.08f, 1.2f, 24f, 0.25f),
    COOL_STUDIO("कूल स्टूडियो", "❄", 10f, 1.12f, 0.96f, -18f, 0.4f),
    WARM_PORTRAIT("वार्म पोर्ट्रेट", "◉", 5f, 1.05f, 1.12f, 16f, 0.2f),
    CINEMATIC("सिनेमैटिक", "◈", -4f, 1.22f, 0.92f, -10f, 0.35f),
    VIVID("विविड पॉप", "◆", 4f, 1.15f, 1.42f, 5f, 0.35f),
    VINTAGE("विंटेज", "◐", -2f, 0.94f, 0.72f, 20f, 0f),
    BLACK_WHITE("ब्लैक एंड व्हाइट", "◑", 4f, 1.25f, 0f, 0f, 0.4f, isGrayscale = true),
}

sealed interface BackgroundOption {
    val labelHindi: String
    val requiresMask: Boolean

    data object Original : BackgroundOption {
        override val labelHindi = "असली"
        override val requiresMask = false
    }

    data object Transparent : BackgroundOption {
        override val labelHindi = "पारदर्शी"
        override val requiresMask = true
    }

    data class BlurOriginal(val radius: Int = 18) : BackgroundOption {
        override val labelHindi = "पोर्ट्रेट ब्लर"
        override val requiresMask = true
    }

    data class SolidColor(
        val id: String,
        override val labelHindi: String,
        val colorArgb: Int,
    ) : BackgroundOption {
        override val requiresMask = true
    }

    data class Gradient(
        val id: String,
        override val labelHindi: String,
        val topColorArgb: Int,
        val bottomColorArgb: Int,
    ) : BackgroundOption {
        override val requiresMask = true
    }

    data class BundledScene(
        val id: String,
        override val labelHindi: String,
        @DrawableRes val resId: Int,
    ) : BackgroundOption {
        override val requiresMask = true
    }

    data class CustomPhoto(
        val uri: Uri,
        override val labelHindi: String = "आपका बैकग्राउंड",
    ) : BackgroundOption {
        override val requiresMask = true
    }
}

object StudioPresets {
    val solidColors = listOf(
        BackgroundOption.SolidColor("white", "सफेद पासपोर्ट", 0xFFFFFFFF.toInt()),
        BackgroundOption.SolidColor("passport_blue", "नीला पासपोर्ट", 0xFF1D6FE2.toInt()),
        BackgroundOption.SolidColor("studio_gray", "स्टूडियो ग्रे", 0xFFD9DEE5.toInt()),
        BackgroundOption.SolidColor("charcoal", "काला स्टूडियो", 0xFF181C24.toInt()),
        BackgroundOption.SolidColor("cream", "क्रीम", 0xFFF7F0E3.toInt()),
        BackgroundOption.SolidColor("emerald", "हरा", 0xFF0F766E.toInt()),
        BackgroundOption.SolidColor("crimson", "लाल", 0xFFB91C1C.toInt()),
        BackgroundOption.SolidColor("sky", "आसमानी", 0xFF38BDF8.toInt()),
    )

    val gradients = listOf(
        BackgroundOption.Gradient("sunset", "सनसेट", 0xFFFF8A5B.toInt(), 0xFF6A2C70.toInt()),
        BackgroundOption.Gradient("aurora", "ओरोरा", 0xFF0F766E.toInt(), 0xFF1E3A8A.toInt()),
        BackgroundOption.Gradient("pastel", "पेस्टल", 0xFFE0C3FC.toInt(), 0xFF8EC5FC.toInt()),
        BackgroundOption.Gradient("midnight", "मिडनाइट", 0xFF0F172A.toInt(), 0xFF334155.toInt()),
    )

    val bundledScenes = listOf(
        BackgroundOption.BundledScene("studio_warm", "वार्म स्टूडियो", R.drawable.img_bg_studio_warm),
        BackgroundOption.BundledScene("office_bokeh", "ऑफिस बोकेह", R.drawable.img_bg_office_bokeh),
        BackgroundOption.BundledScene("nature_golden", "गार्डन धूप", R.drawable.img_bg_nature_golden),
        BackgroundOption.BundledScene("city_night", "रात का शहर", R.drawable.img_bg_city_night),
    )
}

data class AdjustmentParams(
    val brightness: Float = 0f,     // -60f .. +60f
    val contrast: Float = 1f,       // 0.6f .. 1.6f
    val saturation: Float = 1f,     // 0f .. 2f
    val warmth: Float = 0f,         // -40f .. +40f
    val sharpness: Float = 0f,      // 0f .. 1f
    val maskThreshold: Float = 0.5f,// 0.15f .. 0.85f
    val maskFeather: Float = 0.18f, // 0.02f .. 0.45f
    val blurStrength: Int = 18,     // 4 .. 34
)

data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val colorArgb: Int = 0xFFFFFFFF.toInt(),
    val sizeSp: Float = 26f,
    val xFraction: Float = 0.5f,
    val yFraction: Float = 0.82f,
    val hasPillBackground: Boolean = true,
)

data class EditSnapshot(
    val background: BackgroundOption = BackgroundOption.Original,
    val filter: ColorFilterPreset = ColorFilterPreset.NONE,
    val adjustments: AdjustmentParams = AdjustmentParams(),
    val overlays: List<TextOverlayItem> = emptyList(),
)

enum class MessageSender { USER, ASSISTANT }

enum class MessageBadge {
    NONE,
    REAL_LOCAL,
    HONEST_LIMIT,
    ZERO_COST_AUDIT,
}

data class QuickActionChip(
    val label: String,
    val command: String,
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val badge: MessageBadge = MessageBadge.NONE,
    val quickActions: List<QuickActionChip> = emptyList(),
    val isError: Boolean = false,
)

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    PNG("png", "image/png", "PNG"),
    JPG("jpg", "image/jpeg", "JPG"),
}

sealed interface ExportState {
    data object Idle : ExportState
    data object Saving : ExportState
    data class Success(
        val fileName: String,
        val sizeLabel: String,
        val format: ExportFormat,
    ) : ExportState
    data class Error(val messageHindi: String) : ExportState
}
