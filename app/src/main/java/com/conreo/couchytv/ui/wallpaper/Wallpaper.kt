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
import java.io.File

/** Allocated ONCE — recomposition never rebuilds the scrim brushes. */
// Full: darkens the whole wallpaper evenly.
private val ScrimFull = Brush.verticalGradient(
    listOf(
        Color.Black.copy(alpha = 0.55f),
        Color.Black.copy(alpha = 0.25f),
        Color.Black.copy(alpha = 0.45f),
    )
)
// Top & bottom: dark bands only where the status bar and dock/labels sit; the
// middle of the wallpaper stays fully clear (video/aerials keep their punch).
private val ScrimTopBottom = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0.6f),
    0.16f to Color.Black.copy(alpha = 0f),
    0.82f to Color.Black.copy(alpha = 0f),
    1.0f to Color.Black.copy(alpha = 0.5f),
)
// Top only — dark band under the status bar, rest clear.
private val ScrimTop = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0.6f),
    0.20f to Color.Black.copy(alpha = 0f),
    1.0f to Color.Black.copy(alpha = 0f),
)
// Bottom only — dark band under the dock/labels, rest clear.
private val ScrimBottom = Brush.verticalGradient(
    0.0f to Color.Black.copy(alpha = 0f),
    0.80f to Color.Black.copy(alpha = 0f),
    1.0f to Color.Black.copy(alpha = 0.5f),
)

/** Scrim for config.scrimMode: 0 top & bottom, 1 top, 2 bottom, 3 full, 4 off (null). */
internal fun scrimBrush(mode: Int): Brush? = when (mode) {
    4 -> null
    3 -> ScrimFull
    2 -> ScrimBottom
    1 -> ScrimTop
    else -> ScrimTopBottom
}

/** Dim applied over the wallpaper while the dock grid is open. */
internal const val EXPANDED_DIM = 0.45f
internal const val EXPANDED_DIM_ARGB = (EXPANDED_DIM * 255 + 0.5f).toInt() shl 24 // black
/** Overlay alpha above which the pre-dimmed layer alone covers the screen. */
internal const val OVERLAY_OPAQUE = 0.999f
internal const val OVERLAY_HIDDEN = 0.01f

/** Draws [img] center-cropped to fill the whole draw area (like ContentScale.Crop). */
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

/** Decodes a bitmap with an inSampleSize so its width stays near [maxWidth]. */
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
