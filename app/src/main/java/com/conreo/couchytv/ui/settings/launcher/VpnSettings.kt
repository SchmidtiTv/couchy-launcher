package com.conreo.couchytv.ui.settings.launcher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.AppEntry
import com.conreo.couchytv.data.ConfigStore
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.ui.settings.components.AppThumb
import com.conreo.couchytv.ui.settings.components.CheckMark
import com.conreo.couchytv.ui.settings.components.SettingsItem
import com.conreo.couchytv.ui.settings.components.initialFocus
import com.conreo.couchytv.ui.theme.AppIcons
import kotlinx.coroutines.launch

/** The VPN button at the top of the settings sheet: whether it shows and what it opens. */
@Composable
internal fun VpnButtonItems(
    config: LauncherConfig,
    apps: List<AppEntry>,
    store: ConfigStore,
) {
    val scope = rememberCoroutineScope()
    var pickVpn by remember { mutableStateOf(false) }
    val vpnLabel = apps.firstOrNull { it.pkg == config.vpnApp }?.label ?: stringResource(R.string.vpn_system)

    SettingsItem(
        selected = false,
        onClick = { scope.launch { store.update { it.copy(showVpnButton = !it.showVpnButton) } } },
        headlineContent = { Text(stringResource(R.string.show_vpn_button)) },
        supportingContent = { Text(stringResource(R.string.show_vpn_button_sub)) },
        leadingContent = { Icon(AppIcons.Vpn, contentDescription = null) },
        trailingContent = { CheckMark(checked = config.showVpnButton) },
    )
    SettingsItem(
        selected = false,
        enabled = config.showVpnButton,
        onClick = { pickVpn = true },
        headlineContent = { Text(stringResource(R.string.vpn_opens)) },
        supportingContent = { Text(vpnLabel) },
        leadingContent = { Icon(AppIcons.Vpn, contentDescription = null) },
    )

    if (pickVpn) {
        Dialog(onDismissRequest = { pickVpn = false }) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                colors = SurfaceDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.width(380.dp).height(480.dp),
            ) {
                Column(Modifier.fillMaxSize().padding(16.dp)) {
                    Text(
                        stringResource(R.string.vpn_dialog_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp, bottom = 10.dp),
                    )
                    val fv = initialFocus()
                    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        item {
                            SettingsItem(
                                selected = false,
                                onClick = {
                                    scope.launch { store.update { it.copy(vpnApp = "") } }
                                    pickVpn = false
                                },
                                headlineContent = { Text(stringResource(R.string.vpn_system)) },
                                trailingContent = { CheckMark(checked = config.vpnApp.isEmpty()) },
                                modifier = Modifier.focusRequester(fv),
                            )
                        }
                        items(apps.size, key = { apps[it].pkg }) { i ->
                            val app = apps[i]
                            SettingsItem(
                                selected = false,
                                onClick = {
                                    scope.launch { store.update { it.copy(vpnApp = app.pkg) } }
                                    pickVpn = false
                                },
                                headlineContent = { Text(app.label) },
                                leadingContent = { AppThumb(app) },
                                trailingContent = { CheckMark(checked = config.vpnApp == app.pkg) },
                            )
                        }
                    }
                }
            }
        }
    }
}
