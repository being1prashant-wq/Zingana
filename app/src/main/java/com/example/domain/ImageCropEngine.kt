package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class CropTransform(
    val scale: Float = 1f,
    val normOffsetX: Float = 0f,
    val normOffsetY: Float = 0f,
)

data class CropRectResult(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

object ImageCropEngine {
    private const val MAX_SOURCE_DIMENSION = 2048
    private const val MAX_SAVED_CROP_DIMENSION = 1200
    private const val MAX_WIDGET_IPC_DIMENSION = 768

    fun widgetsDir(context: Context): File =
        File(context.filesDir, "widgets").apply { mkdirs() }

    /**
     * Imports a user-selected image URI (JPG, JPEG, PNG, WebP) into private internal storage
     * with EXIF orientation normalization and memory-safe downsampling.
     */
    suspend fun importUriToInternalStorage(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver

                val orientation = resolver.openInputStream(uri)?.use { input ->
                    ExifInterface(input).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL,
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL

                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, boundsOpts)
                }
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                    return@runCatching null
                }

                val sampleSize = calculateInSampleSize(
                    boundsOpts.outWidth,
                    boundsOpts.outHeight,
                    MAX_SOURCE_DIMENSION,
                    MAX_SOURCE_DIMENSION,
                )

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val rawBitmap = resolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOpts)
                } ?: return@runCatching null

                val orientedBitmap = applyExifOrientation(rawBitmap, orientation)
                if (orientedBitmap !== rawBitmap) {
                    rawBitmap.recycle()
                }

                val scaledBitmap = scaleDownIfNeeded(orientedBitmap, MAX_SOURCE_DIMENSION)
                if (scaledBitmap !== orientedBitmap) {
                    orientedBitmap.recycle()
                }

                val outFile = File(widgetsDir(context), "source_${UUID.randomUUID()}.png")
                FileOutputStream(outFile).use { fos ->
                    scaledBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                scaledBitmap.recycle()
                outFile.absolutePath
            }.getOrNull()
        }

    suspend fun loadBitmapForEditor(path: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 1600, 1600)
            BitmapFactory.decodeFile(
                path,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            )
        }.getOrNull()
    }

    /**
     * Computes exact crop rectangle on the source bitmap without stretching or distorting proportions.
     */
    fun computeCropRect(
        imageWidth: Int,
        imageHeight: Int,
        targetAspectRatio: Float,
        transform: CropTransform,
    ): CropRectResult {
        val safeWidth = imageWidth.coerceAtLeast(1)
        val safeHeight = imageHeight.coerceAtLeast(1)
        val safeAspect = targetAspectRatio.coerceIn(0.25f, 4.0f)
        val imageAspect = safeWidth.toFloat() / safeHeight.toFloat()
        val zoom = transform.scale.coerceIn(1f, 8f)
        val normX = transform.normOffsetX.coerceIn(-1f, 1f)
        val normY = transform.normOffsetY.coerceIn(-1f, 1f)

        val baseVisW: Float
        val baseVisH: Float
        if (imageAspect > safeAspect) {
            baseVisW = safeAspect / imageAspect
            baseVisH = 1f
        } else {
            baseVisW = 1f
            baseVisH = imageAspect / safeAspect
        }

        val visW = (baseVisW / zoom).coerceIn(0.01f, 1f)
        val visH = (baseVisH / zoom).coerceIn(0.01f, 1f)

        val maxShiftX = (1f - visW) / 2f
        val maxShiftY = (1f - visH) / 2f

        val centerNormX = (0.5f - normX * maxShiftX).coerceIn(visW / 2f, 1f - visW / 2f)
        val centerNormY = (0.5f - normY * maxShiftY).coerceIn(visH / 2f, 1f - visH / 2f)

        val left = ((centerNormX - visW / 2f) * safeWidth).roundToInt().coerceIn(0, safeWidth - 1)
        val top = ((centerNormY - visH / 2f) * safeHeight).roundToInt().coerceIn(0, safeHeight - 1)
        val cropW = (visW * safeWidth).roundToInt().coerceIn(1, safeWidth - left)
        val cropH = (visH * safeHeight).roundToInt().coerceIn(1, safeHeight - top)

        return CropRectResult(left = left, top = top, width = cropW, height = cropH)
    }

    suspend fun cropAndSaveToInternalStorage(
        context: Context,
        sourcePath: String,
        targetAspectRatio: Float,
        transform: CropTransform,
        existingCroppedPath: String? = null,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val sourceFile = File(sourcePath)
            if (!sourceFile.exists()) return@runCatching null

            val sourceBitmap = BitmapFactory.decodeFile(
                sourcePath,
                BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 },
            ) ?: return@runCatching null

            val rect = computeCropRect(
                imageWidth = sourceBitmap.width,
                imageHeight = sourceBitmap.height,
                targetAspectRatio = targetAspectRatio,
                transform = transform,
            )

            val croppedRaw = Bitmap.createBitmap(
                sourceBitmap,
                rect.left,
                rect.top,
                rect.width,
                rect.height,
            )
            if (croppedRaw !== sourceBitmap) {
                sourceBitmap.recycle()
            }

            val finalBitmap = scaleDownIfNeeded(croppedRaw, MAX_SAVED_CROP_DIMENSION)
            if (finalBitmap !== croppedRaw) {
                croppedRaw.recycle()
            }

            val outFile = File(widgetsDir(context), "cropped_${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { fos ->
                finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            finalBitmap.recycle()

            if (!existingCroppedPath.isNullOrBlank() && existingCroppedPath != outFile.absolutePath) {
                File(existingCroppedPath).delete()
            }

            outFile.absolutePath
        }.getOrNull()
    }

    /**
     * Loads a memory-bounded bitmap for RemoteViews so Binder/system_server widget ceilings
     * are respected across all Android launchers. Applies per-widget corner radius directly
     * onto the bitmap on ALL Android versions (including API 31+ / Xiaomi HyperOS) so each
     * widget independently displays its exact 0dp–36dp corner roundness.
     */
    fun loadBitmapForWidget(
        context: Context,
        croppedPath: String,
        cornerRadiusDp: Int = 14,
        widgetWidthDp: Int = 0,
        widgetHeightDp: Int = 0,
    ): Bitmap? {
        val file = File(croppedPath)
        if (!file.exists()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(croppedPath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(
            bounds.outWidth,
            bounds.outHeight,
            MAX_WIDGET_IPC_DIMENSION,
            MAX_WIDGET_IPC_DIMENSION,
        )

        val decoded = BitmapFactory.decodeFile(
            croppedPath,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        ) ?: return null

        val scaled = scaleDownIfNeeded(decoded, MAX_WIDGET_IPC_DIMENSION)
        if (scaled !== decoded) {
            decoded.recycle()
        }

        val clampedDp = cornerRadiusDp.coerceIn(0, CornerRadiusPresets.MAX_DP)
        if (clampedDp <= 0) {
            return scaled
        }

        // Convert dp radius to bitmap pixels proportionally to how the launcher displays the crop.
        val imageAspect = scaled.width.toFloat() / scaled.height.toFloat()
        val displayWidthDp = if (widgetWidthDp > 0 && widgetHeightDp > 0) {
            val containerAspect = widgetWidthDp.toFloat() / widgetHeightDp.toFloat()
            if (imageAspect > containerAspect) {
                widgetWidthDp.toFloat()
            } else {
                widgetHeightDp.toFloat() * imageAspect
            }
        } else {
            // Fallback reference width (~2x2 widget cell span on typical phones)
            val fallbackLongestDp = 160f
            if (imageAspect >= 1f) fallbackLongestDp else fallbackLongestDp * imageAspect
        }.coerceAtLeast(32f)

        val radiusPx = (clampedDp / displayWidthDp) * scaled.width.toFloat()
        val rounded = roundBitmapCorners(scaled, radiusPx)
        scaled.recycle()
        return rounded
    }

    fun roundBitmapCorners(source: Bitmap, radiusPx: Float): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val rect = Rect(0, 0, source.width, source.height)
        val rectF = RectF(rect)
        val maxRadius = min(source.width, source.height) / 2f
        val safeRadius = radiusPx.coerceIn(0f, maxRadius)

        canvas.drawARGB(0, 0, 0, 0)
        canvas.drawRoundRect(rectF, safeRadius, safeRadius, paint)
        paint.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
        canvas.drawBitmap(source, rect, rect, paint)
        paint.xfermode = null
        return output
    }

    fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (
                (halfHeight / inSampleSize) >= reqHeight &&
                (halfWidth / inSampleSize) >= reqWidth
            ) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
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
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrElse { bitmap }
    }
}
