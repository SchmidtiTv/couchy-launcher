package com.conreo.couchytv.ui.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toDrawable
import com.conreo.couchytv.MainActivity
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.ConfigStore
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

@Composable
internal fun StoreHousekeeping(store: ConfigStore, apps: List<AppEntry>, profileId: String) {
    LaunchedEffect(Unit) {
        delay(10.seconds)
        runCatching { store.collectUnusedPhotos() }
    }
    LaunchedEffect(apps, profileId) {
        if (apps.isNotEmpty()) store.addNewApps(apps.map { it.pkg }.toSet(), profileId)
    }
}

@Composable
internal fun SystemEffects(language: String, transparentWindow: Boolean) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    LaunchedEffect(language) {
        if (MainActivity.currentLocalePref(context) != language) {
            MainActivity.persistLocale(context, language)
            activity?.recreate()
        }
    }
    LaunchedEffect(activity, transparentWindow) {
        activity?.window?.setBackgroundDrawable(
            if (transparentWindow) null
            else Color.Black.toArgb().toDrawable()
        )
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}
