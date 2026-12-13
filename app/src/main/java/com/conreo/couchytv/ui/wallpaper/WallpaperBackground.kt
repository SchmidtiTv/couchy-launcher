package com.conreo.couchytv.ui.wallpaper

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.ui.WALLPAPERS
import com.conreo.couchytv.ui.brush
import com.conreo.couchytv.ui.dimens.VIDEO_SPEEDS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Everything behind the launcher UI: aerial or local video, photo or preset
 * gradient, the dim shown while the dock grid is open, and the readability scrim.
 * Priority: built-in aerials > local video > photo > preset.
 */
@Composable
internal fun WallpaperBackground(
    config: LauncherConfig,
    aerial: String?,
    online: Boolean,
    aerialFailed: Boolean,
    sharp: ImageBitmap?,
    blurred: ImageBitmap?,
    dimmed: Boolean,
    onAerialEnded: () -> Unit,
    onAerialError: () -> Unit,
) {
    val preset = WALLPAPERS[config.wallpaper.coerceIn(0, WALLPAPERS.size - 1)]
    val presetBrush = remember(preset) { preset.brush() }
    // Same gradient with the dock-expanded dim baked in (presets are opaque, so
    // scaling RGB equals black-at-EXPANDED_DIM painted over it).
    val presetBrushDim = remember(preset) {
        val keep = 1f - EXPANDED_DIM
        Brush.linearGradient(
            preset.colors.map { Color(it.red * keep, it.green * keep, it.blue * keep, it.alpha) }
        )
    }
    val videoSpeed = VIDEO_SPEEDS[config.videoSpeed.coerceIn(0, VIDEO_SPEEDS.size - 1)]
    // Dock-expanded overlay: cheap pseudo-blur (tiny bitmap upscaled)
    // + dim, crossfaded. Fill-rate is the bottleneck on TV GPUs, so the
    // open grid paints ONE pre-dimmed full-screen layer, not stacked
    // ones, and alpha is applied at draw time (no offscreen layer).
    // overlayAlpha is only read inside draw lambdas → no recomposition.
    val overlayAlpha by animateFloatAsState(
        targetValue = if (dimmed) 1f else 0f,
        animationSpec = tween(1000),
        label = "dockOverlay",
    )
            // Starting a video wallpaper builds ExoPlayer synchronously on the main
    // thread (~200ms cold on a Chromecast HD), which froze the launch
    // entrance. Hold it until the entrance is over — the same gradient the
    // player shows while buffering is drawn meanwhile, and the clip still
    // fades in. The TLS client is warmed off the main thread in the wait.
    var videoAllowed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch(Dispatchers.IO) { trustAllHttpClient.hashCode() }
        delay(VIDEO_START_DELAY_MS)
        videoAllowed = true
    }
    val playAerial = videoAllowed && aerial != null && online && !aerialFailed
    val playLocalVideo = videoAllowed && !playAerial &&
        config.useVideoWallpaper && config.videoUri.isNotEmpty()
    if (playAerial && aerial != null) {
        VideoWallpaper(
            uri = aerial,
            speed = videoSpeed,
            loop = false, // play once, then shuffle to the next aerial
            coverBrush = presetBrush,
            // Stream failed — a dead clip, or (at power-on) the network
            // isn't ready yet. Fall back to the gradient and retry via
            // onAerialError, instead of sitting on the gradient cover.
            onEnded = onAerialEnded,
            onError = onAerialError,
        )
    } else if (playLocalVideo) {
        VideoWallpaper(uri = config.videoUri, speed = videoSpeed, loop = true, coverBrush = presetBrush)
    } else if (sharp != null) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val a = overlayAlpha
                // Fully covered by the opaque blurred copy → skip the sharp one.
                if (blurred == null || a < OVERLAY_OPAQUE) drawCropped(sharp, 1f)
                if (blurred != null && a > OVERLAY_HIDDEN) drawCropped(blurred, a)
                else if (a > OVERLAY_HIDDEN) drawRect(Color.Black, alpha = EXPANDED_DIM * a)
            }
        )
    } else {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val a = overlayAlpha
                if (a >= OVERLAY_OPAQUE) {
                    drawRect(presetBrushDim) // one layer when open
                } else {
                    drawRect(presetBrush)
                    if (a > OVERLAY_HIDDEN) drawRect(Color.Black, alpha = EXPANDED_DIM * a)
                }
            }
        )
    }
    // Video wallpapers can't be pre-dimmed: dim them with a draw-time alpha.
    if (playAerial || playLocalVideo) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val a = overlayAlpha
                if (a > OVERLAY_HIDDEN) drawRect(Color.Black, alpha = EXPANDED_DIM * a)
            }
        )
    }
    scrimBrush(config.scrimMode)?.let { Box(Modifier.fillMaxSize().background(it)) }
}

/** The photo wallpaper as a sharp copy and a tiny pre-dimmed one, or nulls. */
@Composable
internal fun photoWallpaper(
    store: ConfigStore,
    enabled: Boolean,
    photoId: String,
    version: Int,
): Pair<ImageBitmap?, ImageBitmap?> {
    // ----- wallpaper: decoded off the main thread, downsampled, cached.
    // A ~100px copy is decoded alongside: upscaled by the GPU it looks
    // blurred, and crossfading it in costs one texture blend per frame
    // instead of a full-screen RenderEffect blur (heavy on TV GPUs). -----
    val photo by produceState<Pair<ImageBitmap?, ImageBitmap?>>(
        initialValue = null to null, enabled, photoId, version
    ) {
        value = if (!enabled) null to null
        else withContext(Dispatchers.IO) {
            val f = store.photoFile(photoId)
            if (!f.exists()) null to null
            else runCatching {
                // 1280px is indistinguishable as a scrimmed background but the
                // texture is ~2.3× smaller than 1920 — TV GPUs choke on the
                // first upload of full-res textures. prepareToDraw() moves the
                // upload off the first visible frame.
                val sharp = decodeDownsampled(f, maxWidth = 1280)
                    ?.also { it.prepareToDraw() }?.asImageBitmap()
                // The dock-expanded dim is baked in here, once, so the open grid
                // paints ONE full-screen layer instead of sharp + blur + dim.
                val blurred = decodeDownsampled(f, maxWidth = 96)
                    ?.let { b -> b.copy(b.config ?: Bitmap.Config.RGB_565, true) }
                    ?.also { Canvas(it).drawColor(EXPANDED_DIM_ARGB) }
                    ?.also { it.prepareToDraw() }?.asImageBitmap()
                sharp to blurred
            }.getOrDefault(null to null)
        }
    }
    return photo
}

/** Video wallpaper starts after the launch entrance (450ms wait + ~420ms of animation). */
private const val VIDEO_START_DELAY_MS = 1_200L
