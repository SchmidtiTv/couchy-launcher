package com.conreo.couchytv.ui.home

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Smallest visible-to-the-GPU alpha: content at this alpha is effectively
 * invisible but still DRAWN, so its shaders and textures are ready before the
 * entrance animation starts (alpha 0 would skip drawing entirely).
 */
internal const val PREWARM_ALPHA = 1f / 255f

/**
 * Entrance fade (and optional slide up from below) driven by [progress] 0..1,
 * read only in the draw phase. ModulateAlpha applies the alpha to each draw
 * call instead of rendering into an offscreen layer first — that layer pass
 * ("flush layers") was the biggest single cost of the intro on weak TV GPUs.
 */
internal fun Modifier.introFade(progress: () -> Float, slideUp: Boolean = false) = graphicsLayer {
    val p = progress()
    alpha = p.coerceAtLeast(PREWARM_ALPHA)
    if (slideUp) translationY = (1f - p) * size.height
    compositingStrategy = CompositingStrategy.ModulateAlpha
}
