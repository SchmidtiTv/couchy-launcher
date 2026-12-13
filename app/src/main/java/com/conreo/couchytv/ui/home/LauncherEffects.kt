package com.conreo.couchytv.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
