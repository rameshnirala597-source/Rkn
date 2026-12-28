package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.AdjustmentParams
import com.example.model.BackgroundOption
import com.example.model.ColorFilterPreset
import com.example.model.TextOverlayItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

/**
 * Pure non-generative pixel compositor — 100% preserves person's real face and identity!
 */
class PhotoCompositor(private val context: Context) {

    private var cachedSceneId: String? = null
    private var cachedSceneBitmap: Bitmap? = null
    private var cachedCustomUri: String? = null
    private var cachedCustomBitmap: Bitmap? = null
    private var cachedBlurKey: String? = null
    private var cachedBlurBitmap: Bitmap? = null

    private val hindiTypeface: Typeface by lazy {
        ResourcesCompat.getFont(context, R.font.noto_sans_devanagari) ?: Typeface.DEFAULT_BOLD
    }

    fun clearCaches() {
        cachedSceneId = null
        cachedSceneBitmap = null
        cachedCustomUri = null
        cachedCustomBitmap = null
        cachedBlurKey = null
        cachedBlurBitmap = null
    }

    suspend fun composite(
        original: Bitmap,
        baseMask: FloatArray?,
        manualMaskDelta: FloatArray?,
        healLayer: Bitmap?,
        background: BackgroundOption,
        filter: ColorFilterPreset,
        adjustments: AdjustmentParams,
        overlays: List<TextOverlayItem>,
    ): Bitmap = withContext(Dispatchers.Default) {
        val w = original.width
        val h = original.height
        val sourceFg = healLayer ?: original

        // 1. Apply ColorMatrix grading to foreground/source
        val gradedFg = applyColorGrade(sourceFg, filter, adjustments)

        // 2. Apply unsharp mask sharpening if requested
        val finalFg = if (adjustments.sharpness > 0.05f) {
            val sharp = BitmapUtils.applySharpen(gradedFg, adjustments.sharpness)
            if (gradedFg !== sourceFg) gradedFg.recycle()
            sharp
        } else {
            gradedFg
        }

        // 3. Composite over selected background if masking is active
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val shouldMask = background.requiresMask && baseMask != null && baseMask.size == w * h
        if (!shouldMask) {
            canvas.drawBitmap(finalFg, 0f, 0f, paint)
        } else {
            // Draw background layer
            when (background) {
                is BackgroundOption.Transparent -> {
                    // Leave transparent alpha pixels
                }
                is BackgroundOption.SolidColor -> {
                    canvas.drawColor(background.colorArgb)
                }
                is BackgroundOption.Gradient -> {
                    val shader = LinearGradient(
                        0f, 0f, 0f, h.toFloat(),
                        background.topColorArgb,
                        background.bottomColorArgb,
                        Shader.TileMode.CLAMP,
                    )
                    paint.shader = shader
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
                    paint.shader = null
                }
                is BackgroundOption.BlurOriginal -> {
                    val blurKey = "${original.generationId}_${w}x${h}_${adjustments.blurStrength}"
                    val blurred = if (cachedBlurKey == blurKey && cachedBlurBitmap != null && !cachedBlurBitmap!!.isRecycled) {
                        cachedBlurBitmap!!
                    } else {
                        val b = BitmapUtils.fastBlur(original, adjustments.blurStrength)
                        cachedBlurKey = blurKey
                        cachedBlurBitmap = b
                        b
                    }
                    canvas.drawBitmap(blurred, 0f, 0f, paint)
                }
                is BackgroundOption.BundledScene -> {
                    val sceneKey = "${background.id}_${w}x${h}"
                    val scene = if (cachedSceneId == sceneKey && cachedSceneBitmap != null && !cachedSceneBitmap!!.isRecycled) {
                        cachedSceneBitmap!!
                    } else {
                        val s = BitmapUtils.loadDrawableBitmap(context, background.resId, w, h)
                        cachedSceneId = sceneKey
                        cachedSceneBitmap = s
                        s
                    }
                    canvas.drawBitmap(scene, 0f, 0f, paint)
                }
                is BackgroundOption.CustomPhoto -> {
                    val uriKey = "${background.uri}_${w}x${h}"
                    val bgBmp = if (cachedCustomUri == uriKey && cachedCustomBitmap != null && !cachedCustomBitmap!!.isRecycled) {
                        cachedCustomBitmap!!
                    } else {
                        val loaded = BitmapUtils.loadSafeBitmap(context, background.uri, max(w, h))
                        val scaled = loaded?.let { BitmapUtils.centerCropScale(it, w, h) }
                        if (loaded != null && loaded !== scaled) loaded.recycle()
                        cachedCustomUri = uriKey
                        cachedCustomBitmap = scaled
                        scaled
                    }
                    if (bgBmp != null) {
                        canvas.drawBitmap(bgBmp, 0f, 0f, paint)
                    } else {
                        canvas.drawColor(Color.WHITE)
                    }
                }
                is BackgroundOption.Original -> Unit
            }

            // Apply feathered alpha cutout to foreground
            val cutout = applyAlphaMask(
                source = finalFg,
                baseMask = baseMask,
                manualDelta = manualMaskDelta,
                threshold = adjustments.maskThreshold,
                feather = adjustments.maskFeather,
            )
            canvas.drawBitmap(cutout, 0f, 0f, paint)
            cutout.recycle()
        }

        if (finalFg !== sourceFg) finalFg.recycle()

        // 4. Render Hindi / English text overlays crisply
        if (overlays.isNotEmpty()) {
            drawTextOverlays(canvas, w, h, overlays)
        }

        result
    }

    private fun applyAlphaMask(
        source: Bitmap,
        baseMask: FloatArray,
        manualDelta: FloatArray?,
        threshold: Float,
        feather: Float,
    ): Bitmap {
        val w = source.width
        val h = source.height
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val low = (threshold - feather).coerceIn(0f, 0.98f)
        val high = (threshold + feather).coerceIn(low + 0.02f, 1f)
        val invSpan = 1f / (high - low)

        for (i in pixels.indices) {
            var raw = baseMask[i]
            if (manualDelta != null) {
                raw = (raw + manualDelta[i]).coerceIn(0f, 1f)
            }
            val t = ((raw - low) * invSpan).coerceIn(0f, 1f)
            // Smoothstep curve produces silky anti-aliased hair & shoulder edges
            val smoothAlpha = t * t * (3f - 2f * t)
            val a = (smoothAlpha * 255f).toInt().coerceIn(0, 255)
            pixels[i] = (a shl 24) or (pixels[i] and 0x00FFFFFF)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun applyColorGrade(
        source: Bitmap,
        filter: ColorFilterPreset,
        adjustments: AdjustmentParams,
    ): Bitmap {
        val isNeutral = !filter.isGrayscale &&
            adjustments.brightness in -0.5f..0.5f &&
            adjustments.contrast in 0.99f..1.01f &&
            adjustments.saturation in 0.99f..1.01f &&
            adjustments.warmth in -0.5f..0.5f
        if (isNeutral) return source

        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val cm = ColorMatrix()

        // Saturation / Grayscale
        val sat = if (filter.isGrayscale) 0f else adjustments.saturation
        cm.setSaturation(sat)

        // Contrast + Brightness
        val c = adjustments.contrast
        val t = (1f - c) * 128f + adjustments.brightness
        val wShift = adjustments.warmth * 0.9f
        val tone = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, t + wShift,
                0f, c, 0f, 0f, t + wShift * 0.25f,
                0f, 0f, c, 0f, t - wShift,
                0f, 0f, 0f, 1f, 0f,
            )
        )
        cm.postConcat(tone)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun drawTextOverlays(
        canvas: Canvas,
        w: Int,
        h: Int,
        overlays: List<TextOverlayItem>,
    ) {
        val scaleFactor = max(w, h) / 420f
        for (item in overlays) {
            if (item.text.isBlank()) continue
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.colorArgb
                textSize = item.sizeSp * scaleFactor
                typeface = hindiTypeface
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
                if (!item.hasPillBackground) {
                    setShadowLayer(8f, 0f, 3f, Color.argb(190, 0, 0, 0))
                }
            }
            val cx = item.xFraction.coerceIn(0.1f, 0.9f) * w
            val cy = item.yFraction.coerceIn(0.1f, 0.9f) * h
            val textWidth = textPaint.measureText(item.text)
            val fm = textPaint.fontMetrics
            val textHeight = fm.descent - fm.ascent

            if (item.hasPillBackground) {
                val padX = textPaint.textSize * 0.55f
                val padY = textPaint.textSize * 0.30f
                val pillColor = if (BitmapUtils.isDarkColor(item.colorArgb)) {
                    Color.argb(215, 255, 255, 255)
                } else {
                    Color.argb(195, 14, 17, 23)
                }
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pillColor }
                val rect = RectF(
                    cx - textWidth / 2f - padX,
                    cy - textHeight / 2f - padY,
                    cx + textWidth / 2f + padX,
                    cy + textHeight / 2f + padY,
                )
                val radius = rect.height() * 0.35f
                canvas.drawRoundRect(rect, radius, radius, bgPaint)
            }

            val baseline = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(item.text, cx, baseline, textPaint)
        }
    }
}
