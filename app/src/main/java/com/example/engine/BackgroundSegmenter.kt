package com.example.engine

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class SegmentationResult(
    val mask: FloatArray,
    val width: Int,
    val height: Int,
    val personCoverageRatio: Float,
    val usedColorKeyFallback: Boolean,
)

/**
 * 100% Free, Offline, On-Device AI Background Segmenter using Google ML Kit Selfie Segmentation.
 * Bundled directly in the APK: zero API keys, zero cloud cost (₹0), zero data leaves the phone.
 */
class BackgroundSegmenter {

    private val segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        Segmentation.getClient(options)
    }

    suspend fun segment(bitmap: Bitmap): SegmentationResult = withContext(Dispatchers.Default) {
        try {
            val maskObj = runMlKit(bitmap)
            val upscaled = upscaleMaskBilinear(maskObj, bitmap.width, bitmap.height)
            var fgCount = 0
            for (v in upscaled) {
                if (v >= 0.45f) fgCount++
            }
            val ratio = fgCount.toFloat() / upscaled.size.coerceAtLeast(1).toFloat()

            // If ML Kit finds almost no person (e.g., product/object shot), use smart color-key fallback
            if (ratio < 0.025f) {
                val chromaMask = BitmapUtils.buildColorKeyMask(bitmap)
                var chromaFg = 0
                for (v in chromaMask) {
                    if (v >= 0.5f) chromaFg++
                }
                val chromaRatio = chromaFg.toFloat() / chromaMask.size.coerceAtLeast(1).toFloat()
                SegmentationResult(
                    mask = chromaMask,
                    width = bitmap.width,
                    height = bitmap.height,
                    personCoverageRatio = chromaRatio,
                    usedColorKeyFallback = true,
                )
            } else {
                SegmentationResult(
                    mask = upscaled,
                    width = bitmap.width,
                    height = bitmap.height,
                    personCoverageRatio = ratio,
                    usedColorKeyFallback = false,
                )
            }
        } catch (_: Exception) {
            val chromaMask = BitmapUtils.buildColorKeyMask(bitmap)
            SegmentationResult(
                mask = chromaMask,
                width = bitmap.width,
                height = bitmap.height,
                personCoverageRatio = 0.5f,
                usedColorKeyFallback = true,
            )
        }
    }

    private suspend fun runMlKit(bitmap: Bitmap): SegmentationMask =
        suspendCancellableCoroutine { cont ->
            val inputImage = InputImage.fromBitmap(bitmap, 0)
            segmenter.process(inputImage)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result)
                }
                .addOnFailureListener { error ->
                    if (cont.isActive) cont.resumeWithException(error)
                }
        }

    private fun upscaleMaskBilinear(
        segMask: SegmentationMask,
        targetW: Int,
        targetH: Int,
    ): FloatArray {
        val mw = segMask.width
        val mh = segMask.height
        val buffer = segMask.buffer
        buffer.rewind()
        val raw = FloatArray(mw * mh)
        for (i in raw.indices) {
            raw[i] = if (buffer.hasRemaining()) buffer.float.coerceIn(0f, 1f) else 0f
        }

        val out = FloatArray(targetW * targetH)
        val xRatio = if (targetW > 1) (mw - 1).toFloat() / (targetW - 1) else 0f
        val yRatio = if (targetH > 1) (mh - 1).toFloat() / (targetH - 1) else 0f

        for (y in 0 until targetH) {
            val gy = y * yRatio
            val y0 = gy.toInt().coerceIn(0, mh - 1)
            val y1 = (y0 + 1).coerceIn(0, mh - 1)
            val fy = gy - y0
            val row0 = y0 * mw
            val row1 = y1 * mw
            val outRow = y * targetW

            for (x in 0 until targetW) {
                val gx = x * xRatio
                val x0 = gx.toInt().coerceIn(0, mw - 1)
                val x1 = (x0 + 1).coerceIn(0, mw - 1)
                val fx = gx - x0

                val v00 = raw[row0 + x0]
                val v10 = raw[row0 + x1]
                val v01 = raw[row1 + x0]
                val v11 = raw[row1 + x1]

                val top = v00 + (v10 - v00) * fx
                val bottom = v01 + (v11 - v01) * fx
                out[outRow + x] = (top + (bottom - top) * fy).coerceIn(0f, 1f)
            }
        }
        return out
    }

    fun close() {
        runCatching { segmenter.close() }
    }
}
