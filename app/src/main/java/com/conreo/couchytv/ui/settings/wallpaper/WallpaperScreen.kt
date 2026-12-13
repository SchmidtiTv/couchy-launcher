package com.conreo.couchytv.ui.settings.wallpaper

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.conreo.couchytv.R
import com.conreo.couchytv.data.ConfigEdit
import com.conreo.couchytv.data.LauncherConfig
import com.conreo.couchytv.data.withBuiltinAerials
import com.conreo.couchytv.data.withPresetWallpaper
import com.conreo.couchytv.ui.settings.components.CheckMark
import com.conreo.couchytv.ui.settings.components.SectionLabel
import com.conreo.couchytv.ui.settings.components.SelectorRow
import com.conreo.couchytv.ui.settings.components.SettingsItem
import com.conreo.couchytv.ui.settings.components.initialFocus
import com.conreo.couchytv.ui.theme.AppIcons
import com.conreo.couchytv.ui.theme.WALLPAPERS

/**
 * ONE row per background mode, checkmark = active. Selecting any mode turns
 * the others off. Two groups: Static (color, photo) and Video (aerials, video).
 */
@Composable
internal fun WallpaperScreen(
    config: LauncherConfig,
    onEdit: (ConfigEdit) -> Unit,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            stringResource(R.string.item_wallpaper),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 12.dp, start = 8.dp),
        )
        val f = initialFocus()
        val staticActive = !config.useBuiltinAerials &&
            !config.useVideoWallpaper && !config.useCustomWallpaper

        // Dimming — how much the wallpaper is darkened for icon readability.
        // Applies to any background; "Top & bottom" keeps the centre clear.
        run {
            val names = listOf(
                stringResource(R.string.dim_top_bottom),
                stringResource(R.string.dim_top),
                stringResource(R.string.dim_bottom),
                stringResource(R.string.dim_full),
                stringResource(R.string.dim_off),
            )
            val idx = config.scrimMode.coerceIn(0, names.size - 1)
            SelectorRow(
                modifier = Modifier.focusRequester(f),
                label = stringResource(R.string.dim_label),
                value = names[idx],
                steps = names.size,
                current = idx,
                onSelect = { v -> onEdit { it.copy(scrimMode = v) } },
            )
        }

        /* ---------------- STATIC: color gradient + your own photo ---------------- */
        SectionLabel(stringResource(R.string.wp_section_static))

        // Color gradient mode — checkmark like every other mode; the picker
        // below appears once it's active (mirrors the aerial collection row).
        val presetIdx = config.wallpaper.coerceIn(0, WALLPAPERS.size - 1)
        SettingsItem(
            selected = false, onClick = { onEdit { it.withPresetWallpaper(presetIdx) } },
            headlineContent = { Text(stringResource(R.string.color_gradient)) },
            leadingContent = { Icon(AppIcons.Palette, contentDescription = null) },
            trailingContent = { CheckMark(checked = staticActive) },
        )
        if (staticActive) {
            val presetNames = listOf(
                stringResource(R.string.wp_midnight),
                stringResource(R.string.wp_aurora),
                stringResource(R.string.wp_sunset),
                stringResource(R.string.wp_deep),
                stringResource(R.string.wp_charcoal),
            )
            SelectorRow(
                label = stringResource(R.string.preset_label),
                value = presetNames[presetIdx],
                steps = WALLPAPERS.size,
                current = presetIdx,
                onSelect = { v -> onEdit { it.withPresetWallpaper(v) } },
            )
        }

        // A photo of your own
        SettingsItem(
            selected = false, onClick = onPickPhoto,
            headlineContent = { Text(stringResource(R.string.pick_photo)) },
            supportingContent = { Text(stringResource(R.string.pick_photo_sub)) },
            leadingContent = { Icon(AppIcons.Image, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.useCustomWallpaper) },
        )

        /* ---------------- VIDEO: built-in aerials + your own video ---------------- */
        SectionLabel(stringResource(R.string.wp_section_video))

        // Built-in aerial videos
        SettingsItem(
            selected = false, onClick = { onEdit { it.withBuiltinAerials() } },
            headlineContent = { Text(stringResource(R.string.builtin_aerials)) },
            supportingContent = { Text(stringResource(R.string.builtin_aerials_sub)) },
            leadingContent = { Icon(AppIcons.Play, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.useBuiltinAerials) },
        )
        if (config.useBuiltinAerials) {
            val sourceNames = listOf(
                stringResource(R.string.aerial_src_all),
                stringResource(R.string.aerial_src_apple),
                stringResource(R.string.aerial_src_amazon),
                stringResource(R.string.aerial_src_comm1),
                stringResource(R.string.aerial_src_comm2),
            )
            val idx = config.builtinSource.coerceIn(0, sourceNames.size - 1)
            SelectorRow(
                label = stringResource(R.string.aerial_src_label),
                value = sourceNames[idx],
                steps = sourceNames.size,
                current = idx,
                onSelect = { v -> onEdit { it.copy(builtinSource = v) } },
            )
        }

        // A video file of your own
        SettingsItem(
            selected = false, onClick = onPickVideo,
            headlineContent = { Text(stringResource(R.string.pick_video)) },
            supportingContent = { Text(stringResource(R.string.pick_video_sub)) },
            leadingContent = { Icon(AppIcons.Image, contentDescription = null) },
            trailingContent = { CheckMark(checked = config.useVideoWallpaper) },
        )

        // Playback speed — applies to aerials and your own video.
        run {
            val labels = listOf("0.25×", "0.5×", "0.75×", "1×")
            val idx = config.videoSpeed.coerceIn(0, labels.size - 1)
            SelectorRow(
                label = stringResource(R.string.speed_label),
                value = labels[idx],
                steps = labels.size,
                current = idx,
                onSelect = { v -> onEdit { it.copy(videoSpeed = v) } },
            )
        }
    }
}
