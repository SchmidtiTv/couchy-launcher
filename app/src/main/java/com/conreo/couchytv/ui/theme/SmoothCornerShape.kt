package com.conreo.couchytv.ui.theme

import android.os.Build
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.toPath

class SmoothCornerShape(
    private val radius: Dp,
    private val smoothing: Float = 0.6f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val minDim = size.minDimension
        val r = with(density) { radius.toPx() }.coerceIn(0f, minDim / 2f)
        val degenerate = minDim < 1f || r < 0.5f
        if (!pathClippingIsCheap && !degenerate) {
            return Outline.Rounded(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(r)))
        }
        val path = if (degenerate) null else runCatching {
            RoundedPolygon.rectangle(
                width = size.width,
                height = size.height,
                rounding = CornerRounding(r, smoothing),
                centerX = size.width / 2f,
                centerY = size.height / 2f,
            ).toPath().asComposePath()
        }.getOrNull()
        return if (path != null) Outline.Generic(path)
        else Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
    }
}

private val pathClippingIsCheap = Build.VERSION.SDK_INT >= 33
