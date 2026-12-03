package com.findmycar.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.core.graphics.scale

object ImageUtils {

    private const val DEFAULT_MAX_DIMENSION = 960
    private const val DEFAULT_MAX_BYTES = 280_000
    private const val INITIAL_JPEG_QUALITY = 80
    private const val MIN_JPEG_QUALITY = 35
    private const val QUALITY_STEP = 10

    fun createTempImageUri(context: Context): Uri {
        val timeStamp = SimpleDateFormat("MMddyyyy_HHmmss", Locale.getDefault()).format(Date())
        val imageFileName = "JPEG_${timeStamp}_"
        val storageDir = context.getExternalFilesDir("Pictures")?.apply { mkdirs() }
        val imageFile = File.createTempFile(
            imageFileName,
            ".jpg",
            storageDir
        )
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(
            context,
            authority,
            imageFile
        )
    }

    fun encodeUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = DEFAULT_MAX_DIMENSION,
        maxBytes: Int = DEFAULT_MAX_BYTES
    ): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        inputStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val oriented = applyExifOrientation(context, uri, decoded)
        val scaled = scaleDownIfNeeded(oriented, maxDimension)
        if (scaled !== oriented) {
            oriented.recycle()
        }

        val compressedBytes = compressToBudget(scaled, maxBytes)
        scaled.recycle()

        return Base64.encodeToString(compressedBytes, Base64.NO_WRAP)
    }

    fun decodeBase64ToBytes(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        return runCatching { Base64.decode(base64, Base64.DEFAULT) }.getOrNull()
    }

    fun deleteAppTempImage(context: Context, uri: Uri?) {
        if (uri == null) return
        if (uri.authority != "${context.packageName}.fileprovider") return
        runCatching {
            context.contentResolver.delete(uri, null, null)
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqMaxDimension: Int): Int {
        var inSampleSize = 1
        var longest = max(width, height)
        while (longest / 2 >= reqMaxDimension) {
            inSampleSize *= 2
            longest /= 2
        }
        return inSampleSize
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }

        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) {
            bitmap.recycle()
        }
        return rotated
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap

        val ratio = maxDimension.toFloat() / longest.toFloat()
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return bitmap.scale(targetWidth, targetHeight)
    }

    private fun compressToBudget(bitmap: Bitmap, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        var quality = INITIAL_JPEG_QUALITY
        while (true) {
            output.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
            if (output.size() <= maxBytes || quality <= MIN_JPEG_QUALITY) {
                break
            }
            quality = (quality - QUALITY_STEP).coerceAtLeast(MIN_JPEG_QUALITY)
        }
        return output.toByteArray()
    }
}
