package com.conreo.couchytv.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.conreo.couchytv.ui.theme.tileColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.io.File

@Immutable
data class AppEntry(
    val pkg: String,
    val label: String,
    val banner: ImageBitmap?,
    val icon: ImageBitmap?,
    val autoCategory: String,
    val tile: Color,
    val stamp: Long,
    val firstInstall: Long,
)

object AppRepository {
    const val ALL_APPS_ID = "__all__"

    private val KNOWN = mapOf(
        "com.netflix.ninja" to "streaming",
        "com.google.android.youtube.tv" to "streaming",
        "com.amazon.amazonvideo.livingroom" to "streaming",
        "com.disney.disneyplus" to "streaming",
        "com.wbd.stream" to "streaming",
        "com.hbo.hbonow" to "streaming",
        "com.plexapp.android" to "streaming",
        "tv.twitch.android.viewer" to "streaming",
        "org.jellyfin.androidtv" to "streaming",
        "com.teamsmart.videomanager.tv" to "streaming",
        "org.xbmc.kodi" to "streaming",
        "com.spotify.tv.android" to "music",
        "com.google.android.youtube.tvmusic" to "music",
        "com.aspiro.tidal" to "music",
        "com.valvesoftware.steamlink" to "games",
        "com.limelight" to "games",
        "com.nvidia.geforcenow" to "games",
        "com.retroarch" to "games",
    )

    @Volatile
    var memoryCache: List<AppEntry>? = null
        private set

    private val scanDispatcher = Dispatchers.IO.limitedParallelism(coresLeavingOneForRendering())

    private fun coresLeavingOneForRendering() = (Runtime.getRuntime().availableProcessors() - 1).coerceAtLeast(2)

    private const val LARGEST_CARD_DP = 270
    private const val LEANBACK_BANNER_MIN_PX = 320
    private const val BANNER_MAX_PX = 720
    private const val ICON_PX = 128

    suspend fun scan(context: Context): List<AppEntry> = coroutineScope {
        val pm = context.packageManager
        val cacheDir = File(context.filesDir, "iconcache").apply { mkdirs() }

        val density = context.resources.displayMetrics.density
        val bannerW = (LARGEST_CARD_DP * density).toInt().coerceIn(LEANBACK_BANNER_MIN_PX, BANNER_MAX_PX)
        val bannerH = bannerW * 9 / 16
        val validCacheNames = java.util.Collections.synchronizedSet(HashSet<String>())

        val candidates = LinkedHashMap<String, android.content.pm.ResolveInfo>()
        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
        )
        for (intent in intents) {
            for (ri in pm.queryIntentActivities(intent, 0)) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg != context.packageName && pkg !in candidates) candidates[pkg] = ri
            }
        }

        val previous = memoryCache?.associateBy { it.pkg }
        val entries = candidates.map { (pkg, ri) ->
            async(scanDispatcher) {
                val ai = ri.activityInfo
                val pkgInfo = runCatching { pm.getPackageInfo(pkg, 0) }.getOrNull()
                val stamp = pkgInfo?.lastUpdateTime ?: 0L
                val firstInstall = pkgInfo?.firstInstallTime ?: 0L
                val bannerName = "$pkg-$stamp-b$bannerW.webp"
                val iconName = "$pkg-$stamp-i$ICON_PX.webp"

                previous?.get(pkg)?.takeIf { it.stamp == stamp }?.let { cached ->
                    if (cached.banner != null) validCacheNames.add(bannerName)
                    if (cached.icon != null) validCacheNames.add(iconName)
                    return@async cached
                }

                val bannerDrawable = runCatching { ai.loadBanner(pm) }.getOrNull()
                val banner = if (bannerDrawable == null) null else
                    cachedBitmap(cacheDir, bannerName, Bitmap.Config.ARGB_8888) {
                        runCatching {
                            bannerDrawable.toBitmap(bannerW, bannerH, Bitmap.Config.ARGB_8888)
                        }.getOrNull()
                    }
                val icon = if (banner == null) {
                    cachedBitmap(cacheDir, iconName, Bitmap.Config.ARGB_8888) {
                        runCatching { ri.loadIcon(pm)?.toBitmap(ICON_PX, ICON_PX) }.getOrNull()
                    }
                } else null
                if (banner != null) validCacheNames.add(bannerName)
                if (icon != null) validCacheNames.add(iconName)
                banner?.prepareToDraw()
                icon?.prepareToDraw()

                AppEntry(
                    pkg = pkg,
                    label = runCatching { ri.loadLabel(pm)?.toString() }.getOrNull() ?: pkg,
                    banner = banner?.asImageBitmap(),
                    icon = icon?.asImageBitmap(),
                    autoCategory = autoCategory(ai.applicationInfo),
                    tile = tileColor(pkg),
                    stamp = stamp,
                    firstInstall = firstInstall,
                )
            }
        }.awaitAll()

        cacheDir.listFiles()?.forEach { f ->
            if (f.name !in validCacheNames) runCatching { f.delete() }
        }
        val result = entries.sortedBy { it.label.lowercase() }
        if (result == memoryCache) return@coroutineScope memoryCache!!
        memoryCache = result
        result
    }

    private fun cachedBitmap(
        dir: File,
        name: String,
        config: Bitmap.Config,
        create: () -> Bitmap?,
    ): Bitmap? {
        val f = File(dir, name)
        if (f.exists()) {
            val opts = BitmapFactory.Options().apply { inPreferredConfig = config }
            BitmapFactory.decodeFile(f.absolutePath, opts)?.let { return it }
        }
        val bmp = create() ?: return null
        runCatching {
            f.outputStream().use { out ->
                if (Build.VERSION.SDK_INT >= 30) {
                    bmp.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, 100, out)
                } else {
                    @Suppress("DEPRECATION")
                    bmp.compress(Bitmap.CompressFormat.WEBP, 100, out)
                }
            }
        }
        return bmp
    }

    private fun autoCategory(ai: ApplicationInfo?): String {
        ai ?: return "apps"
        KNOWN[ai.packageName]?.let { return it }
        if (Build.VERSION.SDK_INT >= 26) {
            when (ai.category) {
                ApplicationInfo.CATEGORY_VIDEO -> return "streaming"
                ApplicationInfo.CATEGORY_GAME -> return "games"
                ApplicationInfo.CATEGORY_AUDIO -> return "music"
            }
        }
        @Suppress("DEPRECATION")
        if (ai.flags and ApplicationInfo.FLAG_IS_GAME != 0) return "games"
        return "apps"
    }

    fun sectionsOf(app: AppEntry, config: LauncherConfig): Set<String> {
        val validIds = config.categories.map { it.id }.filter { it != ALL_APPS_ID }.toSet()
        val fallback = config.categories.lastOrNull { it.id != ALL_APPS_ID }?.id ?: "apps"
        val user = config.sections[app.pkg]
        if (user != null) return user.filter { it in validIds }.toSet()
        return setOf(if (app.autoCategory in validIds) app.autoCategory else fallback)
    }

    fun categorize(
        apps: List<AppEntry>,
        config: LauncherConfig,
    ): List<Pair<CategoryCfg, List<AppEntry>>> {
        val byCat = HashMap<String, MutableList<AppEntry>>()
        for (app in apps) {
            for (catId in sectionsOf(app, config)) {
                byCat.getOrPut(catId) { mutableListOf() }.add(app)
            }
        }
        return config.categories.map { cat ->
            if (cat.id == ALL_APPS_ID) {
                val all = if (config.showHidden) apps
                else apps.filter { it.pkg !in config.hidden }
                return@map cat to all.sortedBy { it.label.lowercase() }
            }
            val list = byCat[cat.id].orEmpty()
            val explicit = config.order[cat.id].orEmpty()
            val ordered = list.sortedWith(
                compareBy<AppEntry> {
                    val i = explicit.indexOf(it.pkg)
                    if (i >= 0) i else Int.MAX_VALUE
                }.thenBy { it.firstInstall }
            )
            val visible =
                if (config.showHidden) ordered
                else ordered.filter { it.pkg !in config.hidden }
            cat to visible
        }
    }
}
