package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object BitmapUtils {

    suspend fun loadSafeBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280,
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStreamOrFd(context, uri) { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                // Fallback via ParcelFileDescriptor for certain File Manager providers
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, bounds)
                }
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            var sampleSize = 1
            while (max(bounds.outWidth, bounds.outHeight) / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var decoded: Bitmap? = null
            openStreamOrFd(context, uri) { stream ->
                decoded = BitmapFactory.decodeStream(stream, null, decodeOptions)
            }
            if (decoded == null) {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    decoded = BitmapFactory.decodeFileDescriptor(pfd.fileDescriptor, null, decodeOptions)
                }
            }
            if (decoded == null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                decoded = runCatching {
                    val source = android.graphics.ImageDecoder.createSource(context.contentResolver, uri)
                    android.graphics.ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                        decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                        val maxSide = max(info.size.width, info.size.height)
                        if (maxSide > maxDimension) {
                            val scale = maxDimension.toFloat() / maxSide.toFloat()
                            decoder.setTargetSize(
                                max(1, (info.size.width * scale).toInt()),
                                max(1, (info.size.height * scale).toInt()),
                            )
                        }
                    }
                }.getOrNull()
            }
            val safeDecoded = decoded ?: return@withContext null

            val rotation = readExifRotation(context, uri)
            val rotated = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                val r = Bitmap.createBitmap(safeDecoded, 0, 0, safeDecoded.width, safeDecoded.height, matrix, true)
                if (r !== safeDecoded) safeDecoded.recycle()
                r
            } else {
                safeDecoded
            }

            val largest = max(rotated.width, rotated.height)
            if (largest > maxDimension) {
                val scale = maxDimension.toFloat() / largest.toFloat()
                val newW = max(1, (rotated.width * scale).toInt())
                val newH = max(1, (rotated.height * scale).toInt())
                val scaled = Bitmap.createScaledBitmap(rotated, newW, newH, true)
                if (scaled !== rotated) rotated.recycle()
                scaled
            } else if (rotated.config != Bitmap.Config.ARGB_8888) {
                val copy = rotated.copy(Bitmap.Config.ARGB_8888, false)
                rotated.recycle()
                copy
            } else {
                rotated
            }
        } catch (_: Exception) {
            null
        }
    }

    private inline fun openStreamOrFd(
        context: Context,
        uri: Uri,
        block: (java.io.InputStream) -> Unit,
    ) {
        try {
            context.contentResolver.openInputStream(uri)?.use(block)
        } catch (_: Exception) {
            // Caller will retry via ParcelFileDescriptor fallback
        }
    }

    fun createTempCameraUri(context: Context): Uri? {
        return try {
            val dir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
            val file = java.io.File(dir, "camera_capture_${System.currentTimeMillis()}.jpg")
            androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifRotation(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    fun loadDrawableBitmap(context: Context, resId: Int, targetW: Int, targetH: Int): Bitmap {
        val decoded = BitmapFactory.decodeResource(context.resources, resId)
            ?: return Bitmap.createBitmap(targetW.coerceAtLeast(1), targetH.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        return centerCropScale(decoded, targetW, targetH)
    }

    fun centerCropScale(source: Bitmap, targetW: Int, targetH: Int): Bitmap {
        if (targetW <= 0 || targetH <= 0) return source
        val srcRatio = source.width.toFloat() / source.height.toFloat()
        val dstRatio = targetW.toFloat() / targetH.toFloat()
        val cropW: Int
        val cropH: Int
        val cropX: Int
        val cropY: Int
        if (srcRatio > dstRatio) {
            cropH = source.height
            cropW = (source.height * dstRatio).toInt().coerceIn(1, source.width)
            cropX = (source.width - cropW) / 2
            cropY = 0
        } else {
            cropW = source.width
            cropH = (source.width / dstRatio).toInt().coerceIn(1, source.height)
            cropX = 0
            cropY = (source.height - cropH) / 2
        }
        val cropped = Bitmap.createBitmap(source, cropX, cropY, cropW, cropH)
        val scaled = Bitmap.createScaledBitmap(cropped, targetW, targetH, true)
        if (cropped !== scaled && cropped !== source) cropped.recycle()
        return scaled
    }

    /**
     * Fast separable box blur (2 passes approximates Gaussian blur).
     * Operates on a downscaled copy for ultra-smooth portrait bokeh speed on any phone.
     */
    fun fastBlur(source: Bitmap, radius: Int): Bitmap {
        val r = radius.coerceIn(2, 40)
        val scale = if (max(source.width, source.height) > 520) 0.35f else 0.5f
        val smallW = max(16, (source.width * scale).toInt())
        val smallH = max(16, (source.height * scale).toInt())
        val small = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        val scaledRadius = max(2, (r * scale * 1.1f).toInt())

        val pixels = IntArray(smallW * smallH)
        small.getPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        val temp = IntArray(smallW * smallH)

        repeat(2) {
            boxBlurHorizontal(pixels, temp, smallW, smallH, scaledRadius)
            boxBlurVertical(temp, pixels, smallW, smallH, scaledRadius)
        }

        val blurredSmall = Bitmap.createBitmap(smallW, smallH, Bitmap.Config.ARGB_8888)
        blurredSmall.setPixels(pixels, 0, smallW, 0, 0, smallW, smallH)
        if (small !== source) small.recycle()

        val result = Bitmap.createScaledBitmap(blurredSmall, source.width, source.height, true)
        if (blurredSmall !== result) blurredSmall.recycle()
        return result
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = (r * 2 + 1)
        for (y in 0 until h) {
            val row = y * w
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -r..r) {
                val px = src[row + i.coerceIn(0, w - 1)]
                rSum += (px shr 16) and 0xFF
                gSum += (px shr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val outIdx = row + (x - r).coerceIn(0, w - 1)
                val inIdx = row + (x + r + 1).coerceIn(0, w - 1)
                val pOut = src[outIdx]
                val pIn = src[inIdx]
                rSum += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                gSum += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                bSum += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = (r * 2 + 1)
        for (x in 0 until w) {
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -r..r) {
                val px = src[i.coerceIn(0, h - 1) * w + x]
                rSum += (px shr 16) and 0xFF
                gSum += (px shr 8) and 0xFF
                bSum += px and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = (0xFF shl 24) or ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
                val outIdx = (y - r).coerceIn(0, h - 1) * w + x
                val inIdx = (y + r + 1).coerceIn(0, h - 1) * w + x
                val pOut = src[outIdx]
                val pIn = src[inIdx]
                rSum += ((pIn shr 16) and 0xFF) - ((pOut shr 16) and 0xFF)
                gSum += ((pIn shr 8) and 0xFF) - ((pOut shr 8) and 0xFF)
                bSum += (pIn and 0xFF) - (pOut and 0xFF)
            }
        }
    }

    /**
     * Real unsharp mask sharpening using local 4-neighbor Laplacian kernel.
     * Preserves alpha channel cleanly so transparent cutouts stay crisp!
     */
    fun applySharpen(source: Bitmap, amount: Float): Bitmap {
        val strength = amount.coerceIn(0f, 1.2f) * 1.1f
        if (strength < 0.05f) return source

        val w = source.width
        val h = source.height
        val src = IntArray(w * h)
        val dst = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)

        for (y in 0 until h) {
            val row = y * w
            val rowUp = max(0, y - 1) * w
            val rowDown = min(h - 1, y + 1) * w
            for (x in 0 until w) {
                val idx = row + x
                val c = src[idx]
                val a = (c ushr 24) and 0xFF
                if (a == 0) {
                    dst[idx] = 0
                    continue
                }
                val l = src[row + max(0, x - 1)]
                val r = src[row + min(w - 1, x + 1)]
                val u = src[rowUp + x]
                val d = src[rowDown + x]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val avgR = (((l shr 16) and 0xFF) + ((r shr 16) and 0xFF) + ((u shr 16) and 0xFF) + ((d shr 16) and 0xFF)) / 4
                val avgG = (((l shr 8) and 0xFF) + ((r shr 8) and 0xFF) + ((u shr 8) and 0xFF) + ((d shr 8) and 0xFF)) / 4
                val avgB = ((l and 0xFF) + (r and 0xFF) + (u and 0xFF) + (d and 0xFF)) / 4

                val nr = (cr + (cr - avgR) * strength).toInt().coerceIn(0, 255)
                val ng = (cg + (cg - avgG) * strength).toInt().coerceIn(0, 255)
                val nb = (cb + (cb - avgB) * strength).toInt().coerceIn(0, 255)
                dst[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(dst, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Real corner-sampled smart chroma/color-key fallback mask for product or object photos
     * where ML Kit Selfie Segmentation finds no human person.
     */
    fun buildColorKeyMask(bitmap: Bitmap): FloatArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val samples = mutableListOf<Int>()
        val border = min(w, h).coerceAtLeast(16) / 16
        for (i in 0 until w step max(1, w / 16)) {
            samples.add(pixels[border * w + i])
            samples.add(pixels[(h - 1 - border) * w + i])
        }
        var avgR = 0.0
        var avgG = 0.0
        var avgB = 0.0
        for (px in samples) {
            avgR += (px shr 16) and 0xFF
            avgG += (px shr 8) and 0xFF
            avgB += px and 0xFF
        }
        if (samples.isNotEmpty()) {
            avgR /= samples.size
            avgG /= samples.size
            avgB /= samples.size
        }

        val mask = FloatArray(w * h)
        for (i in pixels.indices) {
            val px = pixels[i]
            val dr = ((px shr 16) and 0xFF) - avgR
            val dg = ((px shr 8) and 0xFF) - avgG
            val db = (px and 0xFF) - avgB
            val dist = sqrt(dr * dr + dg * dg + db * db).toFloat()
            // Smooth ramp: background colors near border tone become transparent (0f)
            mask[i] = ((dist - 32f) / 48f).coerceIn(0f, 1f)
        }
        return mask
    }

    /**
     * Computes real brightness & contrast suggestions from image luminance percentiles.
     */
    fun computeAutoEnhance(bitmap: Bitmap): Pair<Float, Float> {
        val w = bitmap.width
        val h = bitmap.height
        val step = max(1, min(w, h) / 64)
        val hist = IntArray(256)
        var total = 0
        var sum = 0L
        for (y in 0 until h step step) {
            for (x in 0 until w step step) {
                val px = bitmap.getPixel(x, y)
                val lum = (0.299 * Color.red(px) + 0.587 * Color.green(px) + 0.114 * Color.blue(px))
                    .toInt()
                    .coerceIn(0, 255)
                hist[lum]++
                sum += lum
                total++
            }
        }
        if (total == 0) return 6f to 1.12f
        val mean = sum.toFloat() / total
        var cum = 0
        var low = 0
        var high = 255
        for (i in 0..255) {
            cum += hist[i]
            if (cum >= total * 0.03f) {
                low = i
                break
            }
        }
        cum = 0
        for (i in 255 downTo 0) {
            cum += hist[i]
            if (cum >= total * 0.03f) {
                high = i
                break
            }
        }
        val spread = max(40, high - low).toFloat()
        val contrast = (210f / spread).coerceIn(1.04f, 1.32f)
        val brightness = ((132f - mean) * 0.45f).coerceIn(-18f, 26f)
        return brightness to contrast
    }

    /**
     * Applies a soft local blur/heal stamp directly into the working heal overlay bitmap.
     */
    fun applyHealStamp(
        base: Bitmap,
        target: Bitmap,
        cx: Float,
        cy: Float,
        radiusPx: Float,
    ) {
        val r = radiusPx.toInt().coerceIn(8, 120)
        val x0 = (cx.toInt() - r).coerceIn(0, base.width - 1)
        val y0 = (cy.toInt() - r).coerceIn(0, base.height - 1)
        val x1 = (cx.toInt() + r).coerceIn(x0 + 1, base.width)
        val y1 = (cy.toInt() + r).coerceIn(y0 + 1, base.height)
        val pw = x1 - x0
        val ph = y1 - y0
        if (pw < 2 || ph < 2) return

        val patch = Bitmap.createBitmap(base, x0, y0, pw, ph)
        val blurred = fastBlur(patch, max(8, r / 2))
        if (patch !== blurred) patch.recycle()

        val canvas = Canvas(target)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.save()
        val path = android.graphics.Path().apply {
            addCircle(cx, cy, radiusPx * 0.85f, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(path)
        canvas.drawBitmap(blurred, x0.toFloat(), y0.toFloat(), paint)
        canvas.restore()
        blurred.recycle()
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 -> String.format("%.2f MB", bytes / (1024f * 1024f))
            bytes >= 1024 -> String.format("%.0f KB", bytes / 1024f)
            else -> "$bytes B"
        }
    }

    fun isDarkColor(colorArgb: Int): Boolean {
        val lum = 0.299 * abs(Color.red(colorArgb)) +
            0.587 * abs(Color.green(colorArgb)) +
            0.114 * abs(Color.blue(colorArgb))
        return lum < 128
    }
}
