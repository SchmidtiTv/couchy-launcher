package com.conreo.couchytv.ui.wallpaper

import android.util.Log
import android.view.SurfaceView
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient

/**
 * Shared OkHttp client (built once, lazily) that accepts any TLS cert — used
 * ONLY to stream decorative aerial video. Apple's sylvan.apple.com serves a
 * chain many Android-TV trust stores reject, so normal validation kills the
 * wallpaper. No credentials or private data ever go over this client, so
 * skipping validation is acceptable. One instance for the whole app lifetime —
 * OkHttpDataSource never closes it, so sharing is safe.
 */
internal val trustAllHttpClient: OkHttpClient by lazy {
    val trustAll = object : X509TrustManager {
        override fun checkClientTrusted(c: Array<X509Certificate>?, a: String?) {}
        override fun checkServerTrusted(c: Array<X509Certificate>?, a: String?) {}
        override fun getAcceptedIssuers() = arrayOf<X509Certificate>()
    }
    val ctx = SSLContext.getInstance("TLS")
    ctx.init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
    OkHttpClient.Builder()
        .sslSocketFactory(ctx.socketFactory, trustAll)
        .hostnameVerifier { _, _ -> true }
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
}

/**
 * Live video wallpaper behind the launcher, muted, aspect-filled, via ExoPlayer.
 * [loop] true replays the same clip (a user's own single video); false plays it
 * once then calls [onEnded] so aerials shuffle to the next. Releases the decoder
 * while the launcher is hidden and rebuilds it on return.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun VideoWallpaper(
    uri: String,
    speed: Float = 1f,
    loop: Boolean = true,
    coverBrush: Brush,
    onEnded: () -> Unit = {},
    onError: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Slow fondu: a clip is hidden until its FIRST FRAME is actually rendered
    // (i.e. buffered enough to show), then fades up. On a source change the old
    // clip fades out first, so rotations are a symmetric fade out → in instead
    // of a hard cut or a half-buffered pop.
    val alpha = remember { Animatable(0f) }
    var firstFrameGen by remember { mutableIntStateOf(0) }

    // The ExoPlayer — and its hardware video decoder, surface and buffers — is
    // built when the launcher is visible (ON_START) and RELEASED the moment it's
    // hidden (ON_STOP). Holding a scarce hardware codec for a wallpaper nobody's
    // watching while another app is foreground is the launcher's biggest
    // background cost and a needless kill risk; the grid stays warm from cache and
    // the clip re-prepares in a few hundred ms on return. A released decoder also
    // can't churn into a false stall while the SurfaceView has no surface.
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    DisposableEffect(lifecycleOwner) {
        fun build(): ExoPlayer {
            val renderers = DefaultRenderersFactory(context)
                .setEnableDecoderFallback(true) // fall back to SW decoder on odd clips
            // Stream through a trust-all OkHttp client: Apple's sylvan.apple.com
            // serves a cert chain many TV trust stores can't validate ("Trust
            // anchor not found"), which fails the TLS handshake → the aerial never
            // loads (black). Scoped to the wallpaper player only; it fetches
            // nothing but decorative public video, so there's no data to protect.
            val http = OkHttpDataSource.Factory(trustAllHttpClient)
            val dataSource = DefaultDataSource.Factory(context, http)
            val sourceFactory = DefaultMediaSourceFactory(dataSource)
            return ExoPlayer.Builder(context)
                .setRenderersFactory(renderers)
                .setMediaSourceFactory(sourceFactory)
                // A muted, non-interactive wallpaper never seeks, so the default
                // 50s buffer just pins ~25-30MB of RAM. Trim it — but keep >=15s
                // max so a slow TV network doesn't rebuffer visibly on the loop.
                .setLoadControl(
                    DefaultLoadControl.Builder()
                        .setBufferDurationsMs(10_000, 15_000, 2_500, 5_000)
                        .setPrioritizeTimeOverSizeThresholds(true)
                        .build()
                )
                .build().apply {
                    repeatMode = if (loop) Player.REPEAT_MODE_ONE
                        else Player.REPEAT_MODE_OFF
                    volume = 0f
                    videoScalingMode =
                        C.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                    playWhenReady = true
                    setPlaybackSpeed(speed)
                }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START ->
                    if (player == null) player = build()
                Lifecycle.Event.ON_STOP -> {
                    player?.let { runCatching { it.release() } }
                    player = null
                }
                else -> {}
            }
        }
        // Already visible when we enter composition (first launch, config change) →
        // build now instead of waiting for the next ON_START.
        if (player == null &&
            lifecycleOwner.lifecycle.currentState
                .isAtLeast(Lifecycle.State.STARTED)
        ) {
            player = build()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player?.let { runCatching { it.release() } }
            player = null
        }
    }

    // On release the cover is snapped back opaque so the NEXT visible state shows
    // the gradient (not a black hole) until the rebuilt player renders its frame.
    LaunchedEffect(player == null) { if (player == null) alpha.snapTo(0f) }
    LaunchedEffect(player, speed) { player?.setPlaybackSpeed(speed) }

    DisposableEffect(player) {
        val p = player ?: return@DisposableEffect onDispose { }
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { firstFrameGen++ }
            override fun onPlaybackStateChanged(state: Int) {
                // Clip finished (loop off) → advance to the next aerial.
                if (state == Player.STATE_ENDED) onEnded()
            }
            override fun onPlayerError(error: PlaybackException) {
                Log.w("LiteTV", "wallpaper play error ${error.errorCodeName}: $uri")
                onError()
            }
        }
        p.addListener(listener)
        onDispose { p.removeListener(listener) }
    }
    // Load (or reload, after a rebuild on return) the current clip. Keyed on the
    // player too, so coming back from the background re-prepares on the fresh one.
    LaunchedEffect(player, uri) {
        val p = player ?: return@LaunchedEffect
        // Fade the current clip out before swapping (skipped on the first load, or
        // right after a rebuild, when the cover is already up).
        if (alpha.value > 0f) alpha.animateTo(0f, tween(450))
        val genBefore = firstFrameGen
        runCatching {
            p.setMediaItem(MediaItem.fromUri(uri))
            p.prepare()
        }
        // Stall watchdog: if no frame has rendered in 2.5s (a dead/unreachable
        // stream), skip to the next clip instead of sitting on the cover. Cancelled
        // automatically when the uri (or player) changes.
        delay(2_500L)
        // Only a real stall counts. While the app isn't RESUMED the SurfaceView may
        // have no surface, so NO clip can render — tripping here would falsely flag
        // an error and drop to the gradient. Skip unless resumed.
        val resumed = lifecycleOwner.lifecycle.currentState
            .isAtLeast(Lifecycle.State.RESUMED)
        if (firstFrameGen == genBefore && resumed) {
            Log.w("LiteTV", "wallpaper stalled (no frame in 2.5s), skipping: $uri")
            onError()
        }
    }
    // The new clip's first frame is on screen → fade it in slowly.
    LaunchedEffect(firstFrameGen) {
        if (firstFrameGen > 0) alpha.animateTo(1f, tween(1100))
    }
    // SurfaceView, NOT TextureView: it's composited by the system (SurfaceFlinger)
    // on its own thread, so the video never stutters when the UI thread is busy
    // (grid scroll, focus animations) — a TextureView composites on the UI thread
    // and freezes under load. It shows through the transparent window (see
    // MainActivity.setBackgroundDrawable(null)). A SurfaceView can't alpha-blend,
    // so the clip fade is a black cover on top instead: opaque when nothing is
    // shown yet, clear once the frame is up.
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> SurfaceView(ctx) },
            // Bind the surface to whichever player is current. Re-runs when the
            // player is rebuilt on return (the old, released one needs no cleanup);
            // a no-op when it's null after release.
            update = { view -> player?.setVideoSurfaceView(view) },
        )
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { this.alpha = 1f - alpha.value }
                .background(coverBrush)
        )
    }
}
