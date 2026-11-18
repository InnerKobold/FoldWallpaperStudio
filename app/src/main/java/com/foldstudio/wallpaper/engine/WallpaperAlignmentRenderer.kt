package com.foldstudio.wallpaper.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import com.foldstudio.wallpaper.model.PictureAlignment
import com.foldstudio.wallpaper.model.ScaleMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class TransformResult(
    val scaleX: Float,
    val scaleY: Float,
    val translateX: Float,
    val translateY: Float
)

object WallpaperAlignmentRenderer {

    fun computeTransformParams(
        srcWidth: Float,
        srcHeight: Float,
        dstWidth: Float,
        dstHeight: Float,
        alignment: PictureAlignment
    ): TransformResult {
        if (srcWidth <= 0f || srcHeight <= 0f || dstWidth <= 0f || dstHeight <= 0f) {
            return TransformResult(1f, 1f, 0f, 0f)
        }

        val effectiveBiasX = alignment.effectiveBiasX
        val effectiveBiasY = alignment.effectiveBiasY
        val zoom = alignment.clampedZoom

        val baseScale = when (alignment.scaleMode) {
            ScaleMode.FILL -> max(dstWidth / srcWidth, dstHeight / srcHeight)
            ScaleMode.CENTER -> min(dstWidth / srcWidth, dstHeight / srcHeight)
        }
        val scale = baseScale * zoom

        val scaledW = srcWidth * scale
        val scaledH = srcHeight * scale

        val centerX = (dstWidth - scaledW) / 2f
        val centerY = (dstHeight - scaledH) / 2f
        val maxShiftX = abs(dstWidth - scaledW) / 2f
        val maxShiftY = abs(dstHeight - scaledH) / 2f

        val translateX = if (scaledW >= dstWidth) {
            centerX - (effectiveBiasX * maxShiftX)
        } else {
            centerX + (effectiveBiasX * maxShiftX)
        }

        val translateY = if (scaledH >= dstHeight) {
            centerY - (effectiveBiasY * maxShiftY)
        } else {
            centerY + (effectiveBiasY * maxShiftY)
        }

        return TransformResult(
            scaleX = scale,
            scaleY = scale,
            translateX = translateX,
            translateY = translateY
        )
    }

    fun renderAlignedBitmap(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        alignment: PictureAlignment
    ): Bitmap {
        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)
        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        drawAlignedToCanvas(canvas, source, safeW, safeH, alignment)
        return output
    }

    fun drawAlignedToCanvas(
        canvas: Canvas,
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        alignment: PictureAlignment
    ) {
        val safeW = targetWidth.coerceAtLeast(1)
        val safeH = targetHeight.coerceAtLeast(1)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        canvas.drawColor(Color.BLACK)

        val transform = computeTransformParams(
            srcWidth = source.width.toFloat(),
            srcHeight = source.height.toFloat(),
            dstWidth = safeW.toFloat(),
            dstHeight = safeH.toFloat(),
            alignment = alignment
        )

        val matrix = Matrix().apply {
            setScale(transform.scaleX, transform.scaleY)
            postTranslate(transform.translateX, transform.translateY)
        }
        canvas.drawBitmap(source, matrix, paint)

        val dim = alignment.clampedDim
        if (dim > 0.001f) {
            val alpha = (dim * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawColor(Color.argb(alpha, 0, 0, 0))
        }
    }
}
