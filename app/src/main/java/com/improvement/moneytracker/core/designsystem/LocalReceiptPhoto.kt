package com.improvement.moneytracker.core.designsystem

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.improvement.moneytracker.core.model.ThemeMode
import com.improvement.moneytracker.ui.theme.MoneyTokens
import com.improvement.moneytracker.ui.theme.MoneyTrackerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Shared OOM-safe local receipt photo composable that decodes on [Dispatchers.IO] with
 * power-of-two downsampling and EXIF orientation normalization, falling back to a flat
 * tonal placeholder when [photoPath] is null or missing.
 */
@Composable
fun LocalReceiptPhoto(
    photoPath: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = MoneyTokens.TonalCornerRadius,
    maxDimensionPx: Int = 720,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderIcon: ImageVector = Icons.Rounded.ReceiptLong
) {
    val bitmapState by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = photoPath,
        key2 = maxDimensionPx
    ) {
        value = if (photoPath.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                decodeSampledExifReceiptBitmap(
                    path = photoPath,
                    maxDimensionPx = maxDimensionPx
                )
            }
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    val loadedBitmap = bitmapState
    if (loadedBitmap != null) {
        Image(
            bitmap = loadedBitmap,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        )
    } else {
        Box(
            modifier = modifier
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = placeholderIcon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

fun decodeSampledExifReceiptBitmap(
    path: String,
    maxDimensionPx: Int = 720
): ImageBitmap? {
    return runCatching {
        val file = File(path)
        if (!file.exists() || !file.isFile) return null

        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, boundsOptions)
        val rawWidth = boundsOptions.outWidth
        val rawHeight = boundsOptions.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) return null

        val safeMaxDim = maxDimensionPx.coerceAtLeast(64)
        var sampleSize = 1
        while (rawWidth / sampleSize > safeMaxDim || rawHeight / sampleSize > safeMaxDim) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
        val oriented = applyExifOrientation(file.absolutePath, decoded)
        oriented.asImageBitmap()
    }.getOrNull()
}

private fun applyExifOrientation(path: String, source: Bitmap): Bitmap {
    val orientation = runCatching {
        ExifInterface(path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL
        )
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        else -> return source
    }

    val transformed = runCatching {
        Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }.getOrNull() ?: return source

    if (transformed !== source) {
        source.recycle()
    }
    return transformed
}

@Preview(name = "LocalReceiptPhoto Placeholder Light", showBackground = true)
@Composable
private fun LocalReceiptPhotoPlaceholderLightPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.LIGHT) {
        Box(modifier = Modifier.padding(16.dp)) {
            LocalReceiptPhoto(
                photoPath = null,
                contentDescription = "Receipt thumbnail",
                modifier = Modifier.size(64.dp)
            )
        }
    }
}

@Preview(name = "LocalReceiptPhoto Placeholder Dark", showBackground = true)
@Composable
private fun LocalReceiptPhotoPlaceholderDarkPreview() {
    MoneyTrackerTheme(themeMode = ThemeMode.DARK) {
        Box(modifier = Modifier.padding(16.dp)) {
            LocalReceiptPhoto(
                photoPath = null,
                contentDescription = "Receipt thumbnail",
                modifier = Modifier.size(64.dp)
            )
        }
    }
}
