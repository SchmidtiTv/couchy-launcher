package com.conreo.couchytv.ui.home.layout

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

internal const val PREWARM_ALPHA = 1f / 255f

internal fun Modifier.introFade(progress: () -> Float, slideUp: Boolean = false) = graphicsLayer {
    val p = progress()
    alpha = p.coerceAtLeast(PREWARM_ALPHA)
    if (slideUp) translationY = (1f - p) * size.height
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

internal suspend fun awaitFrames(count: Int) = repeat(count) { withFrameNanos {} }
