package com.example

import com.example.engine.HindiCommandParser
import com.example.engine.ParsedStudioCommand
import com.example.model.BackgroundOption
import com.example.model.BrushMode
import com.example.model.ColorFilterPreset
import com.example.model.ExportFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HindiCommandParserTest {

    @Test
    fun removeBackgroundCommand_returnsTransparent() {
        assertEquals(
            ParsedStudioCommand.RemoveBackgroundTransparent,
            HindiCommandParser.parse("बैकग्राउंड हटाओ"),
        )
        assertEquals(
            ParsedStudioCommand.RemoveBackgroundTransparent,
            HindiCommandParser.parse("remove bg"),
        )
    }

    @Test
    fun passportWhiteBackground_returnsSolidWhite() {
        val result = HindiCommandParser.parse("सफेद पासपोर्ट बैकग्राउंड लगाओ")
        assertTrue(result is ParsedStudioCommand.ApplyBackground)
        val bg = (result as ParsedStudioCommand.ApplyBackground).option
        assertTrue(bg is BackgroundOption.SolidColor && bg.id == "white")
    }

    @Test
    fun portraitBlur_returnsBlurOriginal() {
        val result = HindiCommandParser.parse("पोर्ट्रेट ब्लर करो")
        assertTrue(result is ParsedStudioCommand.ApplyBackground)
        assertTrue((result as ParsedStudioCommand.ApplyBackground).option is BackgroundOption.BlurOriginal)
    }

    @Test
    fun clothesChange_returnsHonestLimitNotice() {
        val result = HindiCommandParser.parse("मेरी शर्ट लाल कर दो")
        assertTrue(result is ParsedStudioCommand.HonestLimitNotice)
    }

    @Test
    fun objectRemoval_opensHealBlurWithHonestExplanation() {
        val result = HindiCommandParser.parse("फोटो से वायर हटाओ")
        assertTrue(result is ParsedStudioCommand.OpenBrushMode)
        assertEquals(BrushMode.HEAL_BLUR, (result as ParsedStudioCommand.OpenBrushMode).mode)
    }

    @Test
    fun downloadFormats_areParsedAccurately() {
        assertEquals(
            ParsedStudioCommand.ExportPhoto(ExportFormat.PNG),
            HindiCommandParser.parse("PNG डाउनलोड करो"),
        )
        assertEquals(
            ParsedStudioCommand.ExportPhoto(ExportFormat.JPG),
            HindiCommandParser.parse("JPG सेव करो"),
        )
    }

    @Test
    fun qualityEnhanceAndFilters_areParsedAccurately() {
        assertEquals(
            ParsedStudioCommand.AutoEnhance,
            HindiCommandParser.parse("फोटो की क्वालिटी बढ़ाओ"),
        )
        val bw = HindiCommandParser.parse("ब्लैक एंड व्हाइट करो")
        assertTrue(bw is ParsedStudioCommand.ApplyFilter && bw.preset == ColorFilterPreset.BLACK_WHITE)
    }
}
