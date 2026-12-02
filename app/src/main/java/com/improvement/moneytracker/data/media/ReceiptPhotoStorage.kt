package com.improvement.moneytracker.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

@Singleton
class ReceiptPhotoStorage @Inject constructor(
    @ApplicationContext context: Context
) {
    private val appContext = context.applicationContext

    private fun receiptPhotosDir(): File {
        return File(appContext.filesDir, RECEIPT_PHOTOS_DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    fun createTempCaptureUri(): Uri {
        val tempFile = File(
            appContext.cacheDir,
            "${CAPTURE_PREFIX}${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg"
        )
        return FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            tempFile
        )
    }

    suspend fun persistFromUri(sourceUri: Uri): String? = withContext(Dispatchers.IO) {
        val tempCopy = File(appContext.cacheDir, "import_${UUID.randomUUID()}.tmp")
        try {
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempCopy).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(tempCopy.absolutePath, boundsOptions)
            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                return@withContext null
            }

            val sampleSize = calculateInSampleSize(
                width = boundsOptions.outWidth,
                height = boundsOptions.outHeight,
                maxDimension = MAX_DIMENSION_PX
            )
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
            }
            val decoded = BitmapFactory.decodeFile(tempCopy.absolutePath, decodeOptions)
                ?: return@withContext null

            val rotated = applyExifRotation(decoded, tempCopy.absolutePath)
            val scaled = scaleDownIfNeeded(rotated, MAX_DIMENSION_PX)

            val outputFile = File(
                receiptPhotosDir(),
                "receipt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
            )
            FileOutputStream(outputFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }
            if (scaled !== rotated) scaled.recycle()
            if (rotated !== decoded) rotated.recycle()
            decoded.recycle()

            deleteTempCaptureUri(sourceUri.toString())
            outputFile.absolutePath
        } catch (_: Exception) {
            null
        } finally {
            tempCopy.delete()
        }
    }

    suspend fun readAsJpegBytes(photoPath: String): ByteArray? = withContext(Dispatchers.IO) {
        val file = File(photoPath)
        if (!file.exists() || !file.isFile) return@withContext null
        runCatching { file.readBytes() }.getOrNull()
    }

    suspend fun cleanupStaleCaptures(maxAgeMillis: Long = 60 * 60 * 1000L) = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        appContext.cacheDir.listFiles { file ->
            file.isFile && file.name.startsWith(CAPTURE_PREFIX) && file.lastModified() < cutoff
        }?.forEach { file ->
            runCatching { file.delete() }
        }
    }

    suspend fun deleteTempCaptureUri(uriString: String?) = withContext(Dispatchers.IO) {
        if (uriString.isNullOrBlank()) return@withContext
        runCatching {
            val lastSegment = Uri.parse(uriString).lastPathSegment ?: return@runCatching
            if (lastSegment.startsWith(CAPTURE_PREFIX)) {
                val file = File(appContext.cacheDir, lastSegment)
                if (file.exists()) file.delete()
            }
        }
    }

    suspend fun deletePhotoIfExists(photoPath: String?) = withContext(Dispatchers.IO) {
        if (photoPath.isNullOrBlank()) return@withContext
        runCatching {
            val file = File(photoPath)
            if (file.exists()) file.delete()
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while ((largest / inSampleSize) > maxDimension * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun applyExifRotation(bitmap: Bitmap, filePath: String): Bitmap {
        val orientation = runCatching {
            ExifInterface(filePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / largest.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetWidth, targetHeight, true)
    }

    companion object {
        private const val RECEIPT_PHOTOS_DIR = "receipt_photos"
        private const val CAPTURE_PREFIX = "capture_"
        private const val MAX_DIMENSION_PX = 1024
        private const val JPEG_QUALITY = 80
    }
}
