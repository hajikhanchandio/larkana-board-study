package com.example.data.firebase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

object StudentPhotoPaths {
    const val MAX_DIMENSION_PX = 720
    const val DEFAULT_JPEG_QUALITY = 85
    const val FALLBACK_JPEG_QUALITY = 72
    const val MAX_IMAGE_BYTES = 450 * 1024
    const val MAX_PHOTO_URL_LENGTH = 500
}

object LocalProfilePhotoHelper {
    fun createCameraTempUri(context: Context): Result<Uri> = runCatching {
        val photoDir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        photoDir.listFiles()?.forEach { old ->
            if (System.currentTimeMillis() - old.lastModified() > 24 * 60 * 60 * 1000L) {
                old.delete()
            }
        }
        val file = File(photoDir, "student_camera_${System.currentTimeMillis()}.jpg")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun prepareProfilePhotoBytes(
        context: Context,
        sourceUri: Uri
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: throw IllegalStateException("Could not open the selected image.")

            require(boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                "Selected file is not a valid image."
            }

            val sampleSize = calculateInSampleSize(
                rawWidth = boundsOpts.outWidth,
                rawHeight = boundsOpts.outHeight,
                targetMaxPx = StudentPhotoPaths.MAX_DIMENSION_PX
            )

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalStateException("Could not decode the selected image.")

            val orientation = runCatching {
                resolver.openInputStream(sourceUri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val oriented = applyExifOrientation(decoded, orientation)
            if (oriented !== decoded) decoded.recycle()

            val scaled = scaleBitmapDownIfNeeded(oriented, StudentPhotoPaths.MAX_DIMENSION_PX)
            if (scaled !== oriented) oriented.recycle()

            try {
                compressBitmapToJpegBytes(scaled)
            } finally {
                scaled.recycle()
            }
        }
    }

    internal fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, targetMaxPx: Int): Int {
        var sampleSize = 1
        var longest = max(rawWidth, rawHeight)
        while (longest / 2 >= targetMaxPx) {
            longest /= 2
            sampleSize *= 2
        }
        return sampleSize.coerceAtLeast(1)
    }

    internal fun compressBitmapToJpegBytes(bitmap: Bitmap): ByteArray {
        val firstPass = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, StudentPhotoPaths.DEFAULT_JPEG_QUALITY, firstPass)
        val bytes = firstPass.toByteArray()
        if (bytes.size <= StudentPhotoPaths.MAX_IMAGE_BYTES) {
            check(bytes.isNotEmpty()) { "Processed image is empty." }
            return bytes
        }
        val secondPass = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, StudentPhotoPaths.FALLBACK_JPEG_QUALITY, secondPass)
        val compact = secondPass.toByteArray()
        check(compact.isNotEmpty()) { "Processed image is empty." }
        return compact
    }

    private fun scaleBitmapDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / longest.toFloat()
        val targetW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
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
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
