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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import com.conreo.couchytv.data.BuiltinAerials
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.ui.dimens.VIDEO_SPEEDS
import com.conreo.couchytv.ui.theme.WALLPAPERS
import com.conreo.couchytv.ui.theme.brush
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun Wallpaper(
    store: ConfigStore,
    config: LauncherConfig,
    online: Boolean,
    dimmed: Boolean,
    reloads: Int,
) {
    val context = LocalContext.current
    var rotation by remember { mutableIntStateOf(0) }
    val generation = reloads + rotation
    val (sharp, blurred) = photoWallpaper(store, config.useCustomWallpaper, config.photoId, generation)
    val aerial by produceState<String?>(
        initialValue = null,
        config.useBuiltinAerials, config.builtinSource, generation,
    ) {
        if (!config.useBuiltinAerials) {
            value = null
            return@produceState
        }
        val aerials = withContext(Dispatchers.IO) {
            BuiltinAerials.load(context, config.builtinSource)
        }
        if (aerials.isEmpty()) return@produceState
        val current = value
        var next = aerials.random()
        if (aerials.size > 1) while (next == current) next = aerials.random()
        value = next
        delay(10.minutes)
        rotation++
    }
    var aerialFailed by remember { mutableStateOf(false) }
    LaunchedEffect(aerialFailed, online) {
        if (!aerialFailed) return@LaunchedEffect
        delay(if (online) 2.5.seconds else 6.seconds)
        aerialFailed = false
        rotation++
    }
    WallpaperBackground(
        config = config,
        aerial = aerial,
        online = online,
        aerialFailed = aerialFailed,
        sharp = sharp,
        blurred = blurred,
        dimmed = dimmed,
        onAerialEnded = { rotation++ },
        onAerialError = { aerialFailed = true },
    )
}

@Composable
private fun WallpaperBackground(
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
    val presetBrushDim = remember(preset) {
        val keep = 1f - EXPANDED_DIM
        Brush.linearGradient(
            preset.colors.map { Color(it.red * keep, it.green * keep, it.blue * keep, it.alpha) }
        )
    }
    val videoSpeed = VIDEO_SPEEDS[config.videoSpeed.coerceIn(0, VIDEO_SPEEDS.size - 1)]
    val overlayAlpha by animateFloatAsState(
        targetValue = if (dimmed) 1f else 0f,
        animationSpec = tween(1000),
        label = "dockOverlay",
    )
    var videoAllowed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch(Dispatchers.IO) { trustAllHttpClient.hashCode() }
        delay(VideoStartDelay)
        videoAllowed = true
    }
    val playAerial = videoAllowed && aerial != null && online && !aerialFailed
    val playLocalVideo = videoAllowed && !playAerial &&
        config.useVideoWallpaper && config.videoUri.isNotEmpty()
    if (playAerial && aerial != null) {
        VideoWallpaper(
            uri = aerial,
            speed = videoSpeed,
            loop = false,
            coverBrush = presetBrush,
            onEnded = onAerialEnded,
            onError = onAerialError,
        )
    } else if (playLocalVideo) {
        VideoWallpaper(uri = config.videoUri, speed = videoSpeed, loop = true, coverBrush = presetBrush)
    } else if (sharp != null) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val a = overlayAlpha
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
                    drawRect(presetBrushDim)
                } else {
                    drawRect(presetBrush)
                    if (a > OVERLAY_HIDDEN) drawRect(Color.Black, alpha = EXPANDED_DIM * a)
                }
            }
        )
    }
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

@Composable
private fun photoWallpaper(
    store: ConfigStore,
    enabled: Boolean,
    photoId: String,
    version: Int,
): Pair<ImageBitmap?, ImageBitmap?> {
    val photo by produceState<Pair<ImageBitmap?, ImageBitmap?>>(
        initialValue = null to null, enabled, photoId, version
    ) {
        value = if (!enabled) null to null
        else withContext(Dispatchers.IO) {
            val f = store.photoFile(photoId)
            if (!f.exists()) null to null
            else runCatching {
                val sharp = decodeDownsampled(f, maxWidth = 1280)
                    ?.also { it.prepareToDraw() }?.asImageBitmap()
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

private val VideoStartDelay = 1.2.seconds
