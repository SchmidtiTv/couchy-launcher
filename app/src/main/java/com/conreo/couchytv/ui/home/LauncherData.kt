package com.conreo.couchytv.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.AppRepository
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LauncherState
import com.conreo.couchytv.data.NetStatus
import com.conreo.couchytv.data.networkStatusFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

@Composable
internal fun rememberLauncherState(store: ConfigStore): LauncherState? {
    val state by produceState<LauncherState?>(initialValue = null) {
        store.state.collect { value = it }
    }
    return state
}

@Composable
internal fun rememberInstalledApps(rescanTick: Int): List<AppEntry>? {
    val context = LocalContext.current
    val apps by produceState(initialValue = AppRepository.memoryCache, rescanTick) {
        value = withContext(Dispatchers.Default) { AppRepository.scan(context.applicationContext) }
    }
    return apps
}

@Composable
internal fun rememberNetStatus(): NetStatus {
    val context = LocalContext.current
    val net by remember { networkStatusFlow(context).flowOn(Dispatchers.IO) }
        .collectAsStateWithLifecycle(initialValue = NetStatus())
    return net
}
