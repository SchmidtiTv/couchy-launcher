package com.conreo.couchytv.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.ui.settings.components.QuickActionButton
import com.conreo.couchytv.ui.settings.components.SectionLabel
import com.conreo.couchytv.ui.settings.components.SettingsItem
import com.conreo.couchytv.ui.settings.components.initialFocus
import com.conreo.couchytv.ui.theme.AppIcons

@Composable
internal fun MainScreen(
    onWallpaper: () -> Unit,
    onDisplay: () -> Unit,
    onStatusBar: () -> Unit,
    onApps: () -> Unit,
    onCategories: () -> Unit,
    onProfiles: () -> Unit,
    onWifi: () -> Unit,
    onBluetooth: () -> Unit,
    showVpn: Boolean,
    onVpn: () -> Unit,
    onLauncher: () -> Unit,
    onAndroidSettings: () -> Unit,
    onStockHome: (() -> Unit)?,
    onAbout: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.settings_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 12.dp, start = 8.dp),
        )
        val f = initialFocus()

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            QuickActionButton(
                icon = AppIcons.Wifi,
                label = stringResource(R.string.item_wifi),
                onClick = onWifi,
                modifier = Modifier.weight(1f).focusRequester(f),
            )
            QuickActionButton(
                icon = AppIcons.Bluetooth,
                label = stringResource(R.string.item_bluetooth),
                onClick = onBluetooth,
                modifier = Modifier.weight(1f),
            )
            if (showVpn) {
                QuickActionButton(
                    icon = AppIcons.Vpn,
                    label = stringResource(R.string.item_vpn),
                    onClick = onVpn,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        SectionLabel(stringResource(R.string.group_content))
        SettingsItem(
            selected = false, onClick = onApps,
            headlineContent = { Text(stringResource(R.string.item_app)) },
            supportingContent = { Text(stringResource(R.string.item_app_sub)) },
            leadingContent = { Icon(AppIcons.Apps, contentDescription = null) },
        )
        SettingsItem(
            selected = false, onClick = onCategories,
            headlineContent = { Text(stringResource(R.string.item_sections)) },
            supportingContent = { Text(stringResource(R.string.item_sections_sub)) },
            leadingContent = { Icon(AppIcons.Folder, contentDescription = null) },
        )

        SettingsItem(
            onClick = onProfiles,
            headlineContent = { Text(stringResource(R.string.profiles_title)) },
            supportingContent = { Text(stringResource(R.string.profiles_sub)) },
            leadingContent = { Icon(AppIcons.Profiles, contentDescription = null) },
        )
        SectionLabel(stringResource(R.string.group_appearance))
        SettingsItem(
            selected = false, onClick = onDisplay,
            headlineContent = { Text(stringResource(R.string.item_display)) },
            supportingContent = { Text(stringResource(R.string.item_display_sub)) },
            leadingContent = { Icon(AppIcons.Display, contentDescription = null) },
        )
        SettingsItem(
            selected = false, onClick = onWallpaper,
            headlineContent = { Text(stringResource(R.string.item_wallpaper)) },
            supportingContent = { Text(stringResource(R.string.item_wallpaper_sub)) },
            leadingContent = { Icon(AppIcons.Image, contentDescription = null) },
        )
        SettingsItem(
            selected = false, onClick = onStatusBar,
            headlineContent = { Text(stringResource(R.string.item_statusbar)) },
            supportingContent = { Text(stringResource(R.string.item_statusbar_sub)) },
            leadingContent = { Icon(AppIcons.Wifi, contentDescription = null) },
        )

        SectionLabel(stringResource(R.string.group_system))
        SettingsItem(
            selected = false, onClick = onLauncher,
            headlineContent = { Text(stringResource(R.string.item_launcher_settings)) },
            supportingContent = { Text(stringResource(R.string.item_launcher_settings_sub)) },
            leadingContent = { Icon(painter = painterResource(R.drawable.ic_couch), contentDescription = null, modifier = Modifier.size(24.dp)) },
        )
        SettingsItem(
            selected = false, onClick = onAndroidSettings,
            headlineContent = { Text(stringResource(R.string.item_android_settings)) },
            supportingContent = { Text(stringResource(R.string.item_android_settings_sub)) },
            leadingContent = { Icon(AppIcons.Gear, contentDescription = null) },
        )
        if (onStockHome != null) {
            SettingsItem(
                selected = false, onClick = onStockHome,
                headlineContent = { Text(stringResource(R.string.item_stock_home)) },
                supportingContent = { Text(stringResource(R.string.item_stock_home_sub)) },
                leadingContent = { Icon(AppIcons.Home, contentDescription = null) },
            )
        }
        SettingsItem(
            selected = false, onClick = onAbout,
            headlineContent = { Text(stringResource(R.string.item_about)) },
            leadingContent = { Icon(AppIcons.Info, contentDescription = null) },
        )
    }
}
