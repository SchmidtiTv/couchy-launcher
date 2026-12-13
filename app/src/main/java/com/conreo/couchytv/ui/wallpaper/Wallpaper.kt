package com.conreo.couchytv.ui.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.conreo.couchytv.data.SCRIM_BOTTOM
import com.conreo.couchytv.data.SCRIM_FULL
import com.conreo.couchytv.data.SCRIM_OFF
import com.conreo.couchytv.data.SCRIM_TOP
import java.io.File

private val ScrimFull = Brush.verticalGradient(
    listOf(
        Color.Black.copy(alpha = 0.55f),
        Color.Black.copy(alpha = 0.25f),
        Color.Black.copy(alpha = 0.45f),
    )
)

private val ScrimTopBottom = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0.6f),
    0.16f to Color.Black.copy(alpha = 0f),
    0.82f to Color.Black.copy(alpha = 0f),
    1.0f to Color.Black.copy(alpha = 0.5f),
)

private val ScrimTop = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0.6f),
    0.20f to Color.Black.copy(alpha = 0f),
    1.0f to Color.Black.copy(alpha = 0f),
)

private val ScrimBottom = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0f),
    0.80f to Color.Black.copy(alpha = 0f),
    1.0f to Color.Black.copy(alpha = 0.5f),
)

internal fun scrimBrush(mode: Int): Brush? = when (mode) {
    SCRIM_OFF -> null
    SCRIM_FULL -> ScrimFull
    SCRIM_BOTTOM -> ScrimBottom
    SCRIM_TOP -> ScrimTop
    else -> ScrimTopBottom
}

internal const val EXPANDED_DIM = 0.45f

internal const val EXPANDED_DIM_ARGB = (EXPANDED_DIM * 255 + 0.5f).toInt() shl 24

internal const val OVERLAY_OPAQUE = 0.999f

internal const val OVERLAY_HIDDEN = 0.01f

internal fun DrawScope.drawCropped(img: ImageBitmap, alpha: Float) {
    if (size.width <= 0f || size.height <= 0f) return
    val scale = maxOf(size.width / img.width, size.height / img.height)
    val srcW = (size.width / scale).toInt().coerceIn(1, img.width)
    val srcH = (size.height / scale).toInt().coerceIn(1, img.height)
    drawImage(
        image = img,
        srcOffset = IntOffset((img.width - srcW) / 2, (img.height - srcH) / 2),
        srcSize = IntSize(srcW, srcH),
        dstSize = IntSize(size.width.toInt(), size.height.toInt()),
        alpha = alpha,
    )
}

internal fun decodeDownsampled(file: File, maxWidth: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    if (bounds.outWidth <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxWidth) sample *= 2
    val opts = BitmapFactory.Options().apply {
        inSampleSize = sample
        inPreferredConfig = Bitmap.Config.RGB_565
    }
    return BitmapFactory.decodeFile(file.absolutePath, opts)
}
