package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.ExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ExportResult(
    val uri: Uri,
    val fileName: String,
    val bytesCount: Long,
)

object PhotoExporter {

    suspend fun saveToGallery(
        context: Context,
        bitmap: Bitmap,
        format: ExportFormat,
        jpgBackgroundArgb: Int = Color.WHITE,
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "AIPhotoStudio_$timestamp.${format.extension}"

            val exportBmp = if (format == ExportFormat.JPG && bitmap.hasAlpha()) {
                val flat = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                val c = Canvas(flat)
                c.drawColor(jpgBackgroundArgb)
                c.drawBitmap(bitmap, 0f, 0f, null)
                flat
            } else {
                bitmap
            }

            val bytesOut = ByteArrayOutputStream()
            val compressFmt = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val quality = if (format == ExportFormat.PNG) 100 else 95
            exportBmp.compress(compressFmt, quality, bytesOut)
            val data = bytesOut.toByteArray()
            if (exportBmp !== bitmap) exportBmp.recycle()

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/AIPhotoStudio")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext Result.failure(IllegalStateException("MediaStore URI नहीं बन सका"))

            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(data)
                stream.flush()
            } ?: return@withContext Result.failure(IllegalStateException("आउटपुट स्ट्रीम नहीं खुल सका"))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }

            Result.success(ExportResult(uri = uri, fileName = fileName, bytesCount = data.size.toLong()))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createShareUri(
        context: Context,
        bitmap: Bitmap,
        format: ExportFormat,
    ): Uri? = withContext(Dispatchers.IO) {
        try {
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            // Keep only the latest temporary share file to conserve storage
            exportDir.listFiles()?.forEach { it.delete() }
            val file = File(exportDir, "shared_photo.${format.extension}")

            val exportBmp = if (format == ExportFormat.JPG && bitmap.hasAlpha()) {
                val flat = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                Canvas(flat).apply {
                    drawColor(Color.WHITE)
                    drawBitmap(bitmap, 0f, 0f, null)
                }
                flat
            } else {
                bitmap
            }

            FileOutputStream(file).use { out ->
                val compressFmt = if (format == ExportFormat.PNG) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                exportBmp.compress(compressFmt, if (format == ExportFormat.PNG) 100 else 95, out)
                out.flush()
            }
            if (exportBmp !== bitmap) exportBmp.recycle()

            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: Exception) {
            null
        }
    }

    fun estimateByteSizeLabel(bitmap: Bitmap, format: ExportFormat): String {
        val pixels = bitmap.width.toLong() * bitmap.height.toLong()
        val estBytes = if (format == ExportFormat.PNG) {
            (pixels * 1.45).toLong()
        } else {
            (pixels * 0.34).toLong()
        }
        return "~${BitmapUtils.formatBytes(estBytes)}"
    }
}
