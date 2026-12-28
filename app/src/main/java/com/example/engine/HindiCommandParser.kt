package com.example.engine

import com.example.model.BackgroundOption
import com.example.model.BrushMode
import com.example.model.ColorFilterPreset
import com.example.model.ExportFormat
import com.example.model.QuickActionChip
import com.example.model.StudioPresets

sealed interface ParsedStudioCommand {
    data object RemoveBackgroundTransparent : ParsedStudioCommand
    data class ApplyBackground(val option: BackgroundOption, val replyHindi: String) : ParsedStudioCommand
    data class ApplyFilter(val preset: ColorFilterPreset, val replyHindi: String) : ParsedStudioCommand
    data class AdjustTone(
        val brightnessDelta: Float = 0f,
        val contrastDelta: Float = 0f,
        val saturationDelta: Float = 0f,
        val warmthDelta: Float = 0f,
        val sharpnessDelta: Float = 0f,
        val replyHindi: String,
    ) : ParsedStudioCommand
    data object AutoEnhance : ParsedStudioCommand
    data object ToggleCompare : ParsedStudioCommand
    data object UndoLast : ParsedStudioCommand
    data object ResetAll : ParsedStudioCommand
    data class ExportPhoto(val format: ExportFormat?) : ParsedStudioCommand
    data class OpenBrushMode(val mode: BrushMode, val replyHindi: String) : ParsedStudioCommand
    data class OpenAddText(val suggestedText: String?) : ParsedStudioCommand
    data class HonestLimitNotice(val replyHindi: String, val chips: List<QuickActionChip>) : ParsedStudioCommand
    data class ZeroCostAudit(val replyHindi: String) : ParsedStudioCommand
    data class HelpReply(val replyHindi: String, val chips: List<QuickActionChip>) : ParsedStudioCommand
}

/**
 * 100% Free, Offline, Rule-Based Hindi + Hinglish + English Command Parser.
 * Zero paid LLM calls, instant response, completely transparent about ₹0 capabilities.
 */
object HindiCommandParser {

    fun parse(rawInput: String): ParsedStudioCommand {
        val text = rawInput.trim().lowercase()
        if (text.isEmpty()) {
            return helpResponse()
        }

        // 1. Zero-cost budget / free verification questions
        if (hasAny(text, "बजट", "फ्री", "मुफ्त", "पैसा", "रुपए", "पेड", "api", "cost", "₹0", "zero", "price", "शुल्क", "क्रेडिट कार्ड", "सब्सक्रिप्शन")) {
            return ParsedStudioCommand.ZeroCostAudit(
                replyHindi = "बिल्कुल निश्चिंत रहें — इस ऐप का कुल बजट हमेशा ₹0 है!\n" +
                    "• कोई पेड API, क्रेडिट कार्ड, सब्सक्रिप्शन या क्लाउड सर्वर नहीं।\n" +
                    "• ML Kit Selfie Segmentation सीधे आपके फोन पर ऑफलाइन चलता है।\n" +
                    "• सभी फ़िल्टर, ब्लर, ब्रश, तुलना और JPG/PNG डाउनलोड 100% मुफ्त और लोकल हैं।"
            )
        }

        // 2. Honest AI limits detection (generative cloud-only requests)
        if (hasAny(text, "कपड़", "शर्ट", "टीशर्ट", "ड्रेस", "साड़ी", "सूट", "कुर्ता", "जैकेट", "पैंट", "जींस", "shirt", "dress", "clothes", "outfit", "coat", "saree", "lehenga")) {
            return ParsedStudioCommand.HonestLimitNotice(
                replyHindi = "स्पष्ट जानकारी (₹0 सीमा): असली कपड़े बदलना (AI virtual try-on / diffusion) एक जनरेटिव काम है जिसके लिए महँगे पेड क्लाउड GPU सर्वर लगते हैं। चूँकि आपका बजट सख्त ₹0 है, मैं कोई नकली या पेड API इस्तेमाल नहीं करता।\n\n" +
                    "जो आप यहाँ अभी 100% मुफ्त कर सकते हैं:\n" +
                    "• व्यक्ति की पहचान 100% सुरक्षित रखते हुए बैकग्राउंड बदलें\n" +
                    "• पूरे फोटो का रंग, लाइटिंग और माहौल बदलें\n" +
                    "• HD क्वालिटी और गोल्डन/कूल स्टूडियो टोन लगाएं",
                chips = listOf(
                    QuickActionChip("वार्म स्टूडियो लगाएं", "स्टूडियो बैकग्राउंड लगाओ"),
                    QuickActionChip("गोल्डन लाइट", "गोल्डन आवर"),
                    QuickActionChip("HD क्वालिटी सुधार", "क्वालिटी बढ़ाओ"),
                )
            )
        }

        if (hasAny(text, "चेहरा बदल", "face swap", "बूढ़ा", "जवान", "उम्र", "मुस्कान", "स्माइल", "smile", "बाल बदल", "hair style", "चश्मा लगा", "दाढ़ी", "makeup", "मेकअप")) {
            return ParsedStudioCommand.HonestLimitNotice(
                replyHindi = "स्पष्ट जानकारी (₹0 सीमा): चेहरे का भाव, उम्र, बाल या मेकअप जनरेट करना केवल पेड क्लाउड AI मॉडल से ही संभव है। अच्छी बात यह है कि ऑन-डिवाइस लोकल एडिटिंग में आपका असली चेहरा और पहचान 100% सुरक्षित रहती है — कोई विकृति नहीं होती!",
                chips = listOf(
                    QuickActionChip("HD क्लैरिटी सुधार", "फोटो साफ करो"),
                    QuickActionChip("पोर्ट्रेट ब्लर", "पोर्ट्रेट ब्लर करो"),
                    QuickActionChip("₹0 जानकारी देखें", "क्या मुफ्त है"),
                )
            )
        }

        if (hasAny(text, "कार जोड़", "बाइक जोड़", "पेड़ जोड़", "पंछी जोड़", "कुत्ता", "बिल्ली", "वस्तु जोड़", "add car", "add object", "add dog", "add tree", "add crown")) {
            return ParsedStudioCommand.HonestLimitNotice(
                replyHindi = "स्पष्ट जानकारी (₹0 सीमा): AI से फोटो के अंदर नई असली 3D वस्तुएँ (जैसे कार, जानवर, फूल) जनरेट करना पेड क्लाउड GPU के बिना संभव नहीं है।\n\n" +
                    "मुफ्त विकल्प: आप 'ऑफिस', 'गार्डन', 'स्टूडियो' या 'रात का शहर' बैकग्राउंड लगा सकते हैं, या फोटो पर स्टाइलिश हिंदी टेक्स्ट जोड़ सकते हैं।",
                chips = listOf(
                    QuickActionChip("गार्डन बैकग्राउंड", "पार्क बैकग्राउंड लगाओ"),
                    QuickActionChip("रात का शहर", "रात का शहर बैकग्राउंड"),
                    QuickActionChip("टेक्स्ट जोड़ें", "टेक्स्ट जोड़ो"),
                )
            )
        }

        if (hasAny(text, "आदमी हटा", "लोग हटा", "व्यक्ति हटा", "कार हटा", "तारे हटा", "खंभा हटा", "वायर हटा", "वस्तु हटा", "दाग हटा", "धब्बा हटा", "remove object", "remove person", "erase wire", "object hat")) {
            return ParsedStudioCommand.OpenBrushMode(
                mode = BrushMode.HEAL_BLUR,
                replyHindi = "₹0 ऑफलाइन जानकारी: बड़े ऑब्जेक्ट को AI से दोबारा बनाना (Generative Inpainting) पेड GPU माँगता है। लेकिन छोटे धब्बे, वायर या अनचाही चीज़ों को छुपाने के लिए मैंने आपका 'धब्बा धुंधला करें' ब्रश चालू कर दिया है — उस जगह पर उँगली चलाएं!"
            )
        }

        // 3. Undo / Reset / Compare / Export
        if (hasAny(text, "वापस", "undo", "पिछला", "अंडू", "हटाओ बदलाव")) {
            return ParsedStudioCommand.UndoLast
        }
        if (hasAny(text, "रीसेट", "reset", "असली फोटो", "normal", "पहले जैसा")) {
            return ParsedStudioCommand.ResetAll
        }
        if (hasAny(text, "तुलना", "compare", "पहले और बाद", "before", "after")) {
            return ParsedStudioCommand.ToggleCompare
        }
        if (hasAny(text, "डाउनलोड", "सेव", "save", "download", "export", "गैलरी में सेव")) {
            val fmt = when {
                text.contains("png") || text.contains("पीएनजी") -> ExportFormat.PNG
                text.contains("jpg") || text.contains("jpeg") || text.contains("जेपीजी") -> ExportFormat.JPG
                else -> null
            }
            return ParsedStudioCommand.ExportPhoto(fmt)
        }

        // 4. Text Overlay
        if (hasAny(text, "टेक्स्ट", "लिख", "नाम लिख", "text", "caption", "शीर्षक")) {
            val quoted = Regex("[\"“”']([^\"“”']+)[\"“”']").find(rawInput)?.groupValues?.getOrNull(1)
            return ParsedStudioCommand.OpenAddText(quoted)
        }

        // 5. Brush refinement
        if (hasAny(text, "ब्रश", "मिटा", "erase", "restore", "वापस ला")) {
            val mode = if (hasAny(text, "वापस ला", "restore")) BrushMode.RESTORE_FG else BrushMode.ERASE_BG
            return ParsedStudioCommand.OpenBrushMode(
                mode = mode,
                replyHindi = "${mode.labelHindi} मोड चालू है। ${mode.hintHindi}।"
            )
        }

        // 6. Specific backgrounds (also auto-segments with ML Kit if not yet segmented!)
        if (hasAny(text, "सफेद", "सफ़ेद", "पासपोर्ट", "white", "passport")) {
            val opt = StudioPresets.solidColors.first { it.id == "white" }
            return ParsedStudioCommand.ApplyBackground(opt, "बैकग्राउंड हटाकर साफ सफेद पासपोर्ट बैकग्राउंड लगा दिया गया है।")
        }
        if (hasAny(text, "नीला", "ब्लू", "blue")) {
            val opt = StudioPresets.solidColors.first { it.id == "passport_blue" }
            return ParsedStudioCommand.ApplyBackground(opt, "नीला पासपोर्ट/स्टूडियो बैकग्राउंड लगा दिया गया है।")
        }
        if (hasAny(text, "काला", "ब्लैक", "डार्क", "black", "dark bg")) {
            if (!hasAny(text, "ब्लैक एंड व्हाइट", "black and white", "b&w", "सफेद काला")) {
                val opt = StudioPresets.solidColors.first { it.id == "charcoal" }
                return ParsedStudioCommand.ApplyBackground(opt, "गहरा काला स्टूडियो बैकग्राउंड लगा दिया गया है।")
            }
        }
        if (hasAny(text, "ऑफिस", "दफ्तर", "office", "workspace")) {
            val opt = StudioPresets.bundledScenes.first { it.id == "office_bokeh" }
            return ParsedStudioCommand.ApplyBackground(opt, "आधुनिक सनलिट ऑफिस बोकेह बैकग्राउंड लगा दिया गया है।")
        }
        if (hasAny(text, "पार्क", "गार्डन", "प्रकृति", "जंगल", "हरियाली", "nature", "garden", "park")) {
            val opt = StudioPresets.bundledScenes.first { it.id == "nature_golden" }
            return ParsedStudioCommand.ApplyBackground(opt, "सुनहरे गोल्डन आवर पार्क बैकग्राउंड में आपकी फोटो तैयार है।")
        }
        if (hasAny(text, "रात", "शहर", "नाइट", "city", "night", "street", "बोकेह लाइट")) {
            val opt = StudioPresets.bundledScenes.first { it.id == "city_night" }
            return ParsedStudioCommand.ApplyBackground(opt, "रात के शहर की चमकदार बोकेह लाइट वाला बैकग्राउंड लगा दिया गया है।")
        }
        if (hasAny(text, "स्टूडियो", "वार्म बैकग्राउंड", "studio")) {
            val opt = StudioPresets.bundledScenes.first { it.id == "studio_warm" }
            return ParsedStudioCommand.ApplyBackground(opt, "वार्म मिनिमल फोटोग्राफी स्टूडियो बैकग्राउंड लगा दिया गया है।")
        }
        if (hasAny(text, "सनसेट", "sunset", "ग्रेडिएंट", "gradient", "शाम")) {
            val opt = StudioPresets.gradients.first { it.id == "sunset" }
            return ParsedStudioCommand.ApplyBackground(opt, "खूबसूरत सनसेट ग्रेडिएंट बैकग्राउंड लागू हो गया।")
        }
        if (hasAny(text, "ओरोरा", "aurora")) {
            val opt = StudioPresets.gradients.first { it.id == "aurora" }
            return ParsedStudioCommand.ApplyBackground(opt, "ओरोरा ग्रेडिएंट बैकग्राउंड लगा दिया गया है।")
        }
        if (hasAny(text, "हरा", "green")) {
            val opt = StudioPresets.solidColors.first { it.id == "emerald" }
            return ParsedStudioCommand.ApplyBackground(opt, "हरा स्टूडियो बैकग्राउंड लगा दिया गया है।")
        }
        if (hasAny(text, "लाल", "red")) {
            val opt = StudioPresets.solidColors.first { it.id == "crimson" }
            return ParsedStudioCommand.ApplyBackground(opt, "लाल स्टूडियो बैकग्राउंड लगा दिया गया है।")
        }
        if (hasAny(text, "ब्लर", "धुंधला", "पोर्ट्रेट", "blur", "bokeh", "portrait", "dslr")) {
            return ParsedStudioCommand.ApplyBackground(
                BackgroundOption.BlurOriginal(20),
                "असली बैकग्राउंड को DSLR पोर्ट्रेट जैसा स्मूद ब्लर (बोकेह) कर दिया गया है।"
            )
        }

        // 7. Generic background removal
        if (hasAny(text, "बैकग्राउंड हटा", "bg हटा", "bg hata", "remove bg", "remove background", "कटआउट", "cutout", "transparent", "पारदर्शी", "पीछे का हटा")) {
            return ParsedStudioCommand.RemoveBackgroundTransparent
        }

        // 8. Quality enhancement / lighting presets
        if (hasAny(text, "ब्लैक एंड व्हाइट", "black and white", "black & white", "b&w", "श्वेत श्याम", "मोनोक्रोम")) {
            return ParsedStudioCommand.ApplyFilter(ColorFilterPreset.BLACK_WHITE, "क्लासिक ब्लैक एंड व्हाइट फ़िल्टर लगा दिया गया है।")
        }
        if (hasAny(text, "गोल्डन", "सुनहरी", "golden", "धूप")) {
            return ParsedStudioCommand.ApplyFilter(ColorFilterPreset.GOLDEN_HOUR, "सुनहरी गोल्डन आवर लाइटिंग और गर्माहट लागू हो गई।")
        }
        if (hasAny(text, "सिनेमैटिक", "cinematic", "फिल्मी", "मूवी")) {
            return ParsedStudioCommand.ApplyFilter(ColorFilterPreset.CINEMATIC, "सिनेमैटिक कंट्रास्ट और कूल फिल्म टोन लागू हो गया।")
        }
        if (hasAny(text, "विंटेज", "vintage", "पुरानी", "रेट्रो", "retro")) {
            return ParsedStudioCommand.ApplyFilter(ColorFilterPreset.VINTAGE, "वार्म विंटेज रेट्रो लुक लागू हो गया।")
        }
        if (hasAny(text, "कूल", "ठंड", "cool")) {
            return ParsedStudioCommand.ApplyFilter(ColorFilterPreset.COOL_STUDIO, "कूल स्टूडियो लाइटिंग टोन लागू हो गया।")
        }
        if (hasAny(text, "वार्म", "गर्म", "warm")) {
            return ParsedStudioCommand.ApplyFilter(ColorFilterPreset.WARM_PORTRAIT, "वार्म पोर्ट्रेट कलर ग्रेडिंग लागू हो गई।")
        }
        if (hasAny(text, "विविड", "vivid", "रंगीन", "चटकीला", "pop")) {
            return ParsedStudioCommand.ApplyFilter(ColorFilterPreset.VIVID, "विविड पॉप कलर बूस्ट लागू हो गया।")
        }
        if (hasAny(text, "क्वालिटी", "गुणवत्ता", "साफ", "बेहतर", "hd", "enhance", "improve", "सुधार", "क्लियर", "sharp", "तीक्ष्ण")) {
            return ParsedStudioCommand.AutoEnhance
        }

        // 9. Fine tone adjustments
        if (hasAny(text, "चमक बढ़ा", "रोशनी बढ़ा", "ब्राइट", "bright", "light badha", "उजाला")) {
            return ParsedStudioCommand.AdjustTone(brightnessDelta = 14f, replyHindi = "फोटो की चमक (Brightness) बढ़ा दी गई है।")
        }
        if (hasAny(text, "चमक कम", "रोशनी कम", "अंधेरा", "darker", "dim")) {
            return ParsedStudioCommand.AdjustTone(brightnessDelta = -14f, replyHindi = "फोटो की चमक थोड़ी कम कर दी गई है।")
        }
        if (hasAny(text, "कंट्रास्ट", "contrast")) {
            return ParsedStudioCommand.AdjustTone(contrastDelta = 0.14f, replyHindi = "कंट्रास्ट बेहतर किया गया है ताकि फोटो ज़्यादा उभरे।")
        }
        if (hasAny(text, "रंग बढ़ा", "सैचुरेशन", "saturation")) {
            return ParsedStudioCommand.AdjustTone(saturationDelta = 0.22f, replyHindi = "फोटो के रंग और गहरे कर दिए गए हैं।")
        }

        return helpResponse()
    }

    private fun hasAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }

    private fun helpResponse(): ParsedStudioCommand.HelpReply {
        return ParsedStudioCommand.HelpReply(
            replyHindi = "मैं आपका 100% मुफ्त ऑन-डिवाइस हिंदी फोटो असिस्टेंट हूँ। आप नीचे दिए बटन टैप करें या ऐसे लिखकर बताएं:\n" +
                "• \"बैकग्राउंड हटाओ\"\n" +
                "• \"सफेद पासपोर्ट बैकग्राउंड लगाओ\"\n" +
                "• \"पोर्ट्रेट ब्लर करो\"\n" +
                "• \"क्वालिटी बढ़ाओ / HD सुधार\"\n" +
                "• \"गोल्डन आवर लाइट लगाओ\"",
            chips = listOf(
                QuickActionChip("बैकग्राउंड हटाओ", "बैकग्राउंड हटाओ"),
                QuickActionChip("वार्म स्टूडियो", "स्टूडियो बैकग्राउंड लगाओ"),
                QuickActionChip("HD सुधार", "क्वालिटी बढ़ाओ"),
                QuickActionChip("पोर्ट्रेट ब्लर", "पोर्ट्रेट ब्लर करो"),
            )
        )
    }
}
