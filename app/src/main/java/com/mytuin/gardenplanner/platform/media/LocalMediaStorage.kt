package com.mytuin.gardenplanner.platform.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StoredMediaFiles(
    val filePath: String,
    val thumbnailPath: String,
)

@Singleton
class LocalMediaStorage
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val mediaDir: File
            get() = File(context.filesDir, MEDIA_DIR_NAME).apply { mkdirs() }

        suspend fun importFromUri(uri: Uri): StoredMediaFiles =
            withContext(Dispatchers.IO) {
                val id = UUID.randomUUID().toString()
                val fullFileName = "img_${id}.jpg"
                val thumbFileName = "thumb_${id}.jpg"
                val fullFile = File(mediaDir, fullFileName)
                val thumbFile = File(mediaDir, thumbFileName)
                try {
                    val orientation = readExifOrientation(uri)
                    val decoded =
                        decodeSampledBitmap(uri, MAX_FULL_DIMENSION_PX)
                            ?: throw IOException("Unable to decode image from URI")
                    val oriented = applyExifOrientation(decoded, orientation)
                    if (oriented !== decoded) decoded.recycle()

                    val scaledFull = scaleDownIfNeeded(oriented, MAX_FULL_DIMENSION_PX)
                    if (scaledFull !== oriented) oriented.recycle()
                    writeJpeg(scaledFull, fullFile, FULL_JPEG_QUALITY)

                    val scaledThumb = scaleDownIfNeeded(scaledFull, MAX_THUMB_DIMENSION_PX)
                    writeJpeg(scaledThumb, thumbFile, THUMB_JPEG_QUALITY)
                    if (scaledThumb !== scaledFull) scaledThumb.recycle()
                    scaledFull.recycle()

                    StoredMediaFiles(
                        filePath = fullFileName,
                        thumbnailPath = thumbFileName,
                    )
                } catch (e: IOException) {
                    fullFile.delete()
                    thumbFile.delete()
                    throw e
                } catch (e: SecurityException) {
                    fullFile.delete()
                    thumbFile.delete()
                    throw IOException("Image access denied", e)
                } catch (e: OutOfMemoryError) {
                    fullFile.delete()
                    thumbFile.delete()
                    throw IOException("Image too large to process", e)
                }
            }

        fun resolveSafeFile(relativePath: String): File? {
            if (relativePath.isBlank() || relativePath.contains('/') || relativePath.contains('\\') || relativePath.contains("..")) {
                return null
            }
            return runCatching {
                val root = mediaDir.canonicalFile
                val target = File(root, relativePath).canonicalFile
                if (target.parentFile == root && target.exists()) target else null
            }.getOrNull()
        }

        suspend fun deleteFiles(
            filePath: String,
            thumbnailPath: String,
        ) = withContext(Dispatchers.IO) {
            resolveSafeFile(filePath)?.delete()
            resolveSafeFile(thumbnailPath)?.delete()
        }

        private fun readExifOrientation(uri: Uri): Int =
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.onFailure {
                Log.w(TAG, "EXIF orientation unreadable; using normal orientation")
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        private fun decodeSampledBitmap(
            uri: Uri,
            maxDimension: Int,
        ): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return null

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDimension || (bounds.outHeight / sampleSize) > maxDimension) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            return context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }

        private fun applyExifOrientation(
            source: Bitmap,
            orientation: Int,
        ): Bitmap {
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                    matrix.setRotate(180f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.setRotate(90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.setRotate(-90f)
                    matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
                else -> return source
            }
            return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        }

        private fun scaleDownIfNeeded(
            source: Bitmap,
            maxDimension: Int,
        ): Bitmap {
            val largest = maxOf(source.width, source.height)
            if (largest <= maxDimension) return source
            val ratio = maxDimension.toFloat() / largest.toFloat()
            val targetWidth = (source.width * ratio).toInt().coerceAtLeast(1)
            val targetHeight = (source.height * ratio).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
        }

        private fun writeJpeg(
            bitmap: Bitmap,
            destination: File,
            quality: Int,
        ) {
            FileOutputStream(destination).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) {
                    throw IOException("Failed to write compressed JPEG")
                }
            }
        }

        private companion object {
            const val TAG = "LocalMediaStorage"
            const val MEDIA_DIR_NAME = "media"
            const val MAX_FULL_DIMENSION_PX = 1600
            const val MAX_THUMB_DIMENSION_PX = 320
            const val FULL_JPEG_QUALITY = 82
            const val THUMB_JPEG_QUALITY = 78
        }
    }
