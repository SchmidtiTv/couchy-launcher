package com.conreo.couchytv.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// Path data from Tabler Icons 3.58.0, outline set (https://tabler.io/icons).
// MIT License, Copyright (c) 2020-2026 Paweł Kuna.
// Tabler draws on a 24x24 viewport with stroke width 2, round caps and joins
// and no fill; the builder below reproduces that.
private fun icon(name: String, vararg d: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(d.joinToString(" ")),
        fill = null,
        stroke = SolidColor(Color.White),
        strokeLineWidth = 2f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ).build()

object AppIcons {
    // player-play
    val Play by lazy {
        icon(
            "Play",
            "M7 4v16l13 -8l-13 -8",
        )
    }
    // arrows-move
    val Move by lazy {
        icon(
            "Move",
            "M18 9l3 3l-3 3",
            "M15 12h6",
            "M6 9l-3 3l3 3",
            "M3 12h6",
            "M9 18l3 3l3 -3",
            "M12 15v6",
            "M15 6l-3 -3l-3 3",
            "M12 3v6",
        )
    }
    // eye-off
    val Hide by lazy {
        icon(
            "Hide",
            "M10.585 10.587a2 2 0 0 0 2.829 2.828",
            "M16.681 16.673a8.717 8.717 0 0 1 -4.681 1.327c-3.6 0 -6.6 -2 -9 -6c1.272 -2.12 2.712 -3.678 4.32 -4.674m2.86 -1.146a9.055 9.055 0 0 1 1.82 -.18c3.6 0 6.6 2 9 6c-.666 1.11 -1.379 2.067 -2.138 2.87",
            "M3 3l18 18",
        )
    }
    // eye
    val Show by lazy {
        icon(
            "Show",
            "M10 12a2 2 0 1 0 4 0a2 2 0 0 0 -4 0",
            "M21 12c-2.4 4 -5.4 6 -9 6c-3.6 0 -6.6 -2 -9 -6c2.4 -4 5.4 -6 9 -6c3.6 0 6.6 2 9 6",
        )
    }
    // info-circle
    val Info by lazy {
        icon(
            "Info",
            "M3 12a9 9 0 1 0 18 0a9 9 0 0 0 -18 0",
            "M12 9h.01",
            "M11 12h1v4h1",
        )
    }
    // circle-x
    val Stop by lazy {
        icon(
            "Stop",
            "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0",
            "M10 10l4 4m0 -4l-4 4",
        )
    }
    // trash
    val Delete by lazy {
        icon(
            "Delete",
            "M4 7l16 0",
            "M10 11l0 6",
            "M14 11l0 6",
            "M5 7l1 12a2 2 0 0 0 2 2h8a2 2 0 0 0 2 -2l1 -12",
            "M9 7v-3a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v3",
        )
    }
    // plus
    val Add by lazy {
        icon(
            "Add",
            "M12 5l0 14",
            "M5 12l14 0",
        )
    }
    // arrow-up
    val Up by lazy {
        icon(
            "Up",
            "M12 5l0 14",
            "M18 11l-6 -6",
            "M6 11l6 -6",
        )
    }
    // arrow-down
    val Down by lazy {
        icon(
            "Down",
            "M12 5l0 14",
            "M18 13l-6 6",
            "M6 13l6 6",
        )
    }
    // shield-lock
    val Vpn by lazy {
        icon(
            "Vpn",
            "M12 3a12 12 0 0 0 8.5 3a12 12 0 0 1 -8.5 15a12 12 0 0 1 -8.5 -15a12 12 0 0 0 8.5 -3",
            "M11 11a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
            "M12 12l0 2.5",
        )
    }
    // wifi
    val Wifi by lazy {
        icon(
            "Wifi",
            "M12 18l.01 0",
            "M9.172 15.172a4 4 0 0 1 5.656 0",
            "M6.343 12.343a8 8 0 0 1 11.314 0",
            "M3.515 9.515c4.686 -4.687 12.284 -4.687 17 0",
        )
    }
    // wifi-off
    val WifiOff by lazy {
        icon(
            "WifiOff",
            "M12 18l.01 0",
            "M9.172 15.172a4 4 0 0 1 5.656 0",
            "M6.343 12.343a7.963 7.963 0 0 1 3.864 -2.14m4.163 .155a7.965 7.965 0 0 1 3.287 2",
            "M3.515 9.515a12 12 0 0 1 3.544 -2.455m3.101 -.92a12 12 0 0 1 10.325 3.374",
            "M3 3l18 18",
        )
    }
    // network
    val Ethernet by lazy {
        icon(
            "Ethernet",
            "M6 9a6 6 0 1 0 12 0a6 6 0 0 0 -12 0",
            "M12 3c1.333 .333 2 2.333 2 6s-.667 5.667 -2 6",
            "M12 3c-1.333 .333 -2 2.333 -2 6s.667 5.667 2 6",
            "M6 9h12",
            "M3 20h7",
            "M14 20h7",
            "M10 20a2 2 0 1 0 4 0a2 2 0 0 0 -4 0",
            "M12 15v3",
        )
    }
    // check
    val Check by lazy {
        icon(
            "Check",
            "M5 12l5 5l10 -10",
        )
    }
    // pencil
    val Pencil by lazy {
        icon(
            "Pencil",
            "M4 20h4l10.5 -10.5a2.828 2.828 0 1 0 -4 -4l-10.5 10.5v4",
            "M13.5 6.5l4 4",
        )
    }
    // photo
    val Image by lazy {
        icon(
            "Image",
            "M15 8h.01",
            "M3 6a3 3 0 0 1 3 -3h12a3 3 0 0 1 3 3v12a3 3 0 0 1 -3 3h-12a3 3 0 0 1 -3 -3v-12",
            "M3 16l5 -5c.928 -.893 2.072 -.893 3 0l5 5",
            "M14 14l1 -1c.928 -.893 2.072 -.893 3 0l3 3",
        )
    }
    // layout-grid
    val Apps by lazy {
        icon(
            "Apps",
            "M4 5a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1l0 -4",
            "M14 5a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1l0 -4",
            "M4 15a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1l0 -4",
            "M14 15a1 1 0 0 1 1 -1h4a1 1 0 0 1 1 1v4a1 1 0 0 1 -1 1h-4a1 1 0 0 1 -1 -1l0 -4",
        )
    }
    // device-floppy
    val Save by lazy {
        icon(
            "Save",
            "M6 4h10l4 4v10a2 2 0 0 1 -2 2h-12a2 2 0 0 1 -2 -2v-12a2 2 0 0 1 2 -2",
            "M10 14a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M14 4l0 4l-6 0l0 -4",
        )
    }
    // folder
    val Folder by lazy {
        icon(
            "Folder",
            "M5 4h4l3 3h7a2 2 0 0 1 2 2v8a2 2 0 0 1 -2 2h-14a2 2 0 0 1 -2 -2v-11a2 2 0 0 1 2 -2",
        )
    }
    // settings
    val Gear by lazy {
        icon(
            "Gear",
            "M10.325 4.317c.426 -1.756 2.924 -1.756 3.35 0a1.724 1.724 0 0 0 2.573 1.066c1.543 -.94 3.31 .826 2.37 2.37a1.724 1.724 0 0 0 1.065 2.572c1.756 .426 1.756 2.924 0 3.35a1.724 1.724 0 0 0 -1.066 2.573c.94 1.543 -.826 3.31 -2.37 2.37a1.724 1.724 0 0 0 -2.572 1.065c-.426 1.756 -2.924 1.756 -3.35 0a1.724 1.724 0 0 0 -2.573 -1.066c-1.543 .94 -3.31 -.826 -2.37 -2.37a1.724 1.724 0 0 0 -1.065 -2.572c-1.756 -.426 -1.756 -2.924 0 -3.35a1.724 1.724 0 0 0 1.066 -2.573c-.94 -1.543 .826 -3.31 2.37 -2.37c1 .608 2.296 .07 2.572 -1.065",
            "M9 12a3 3 0 1 0 6 0a3 3 0 0 0 -6 0",
        )
    }
    // adjustments-horizontal
    val Display by lazy {
        icon(
            "Display",
            "M12 6a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M4 6l8 0",
            "M16 6l4 0",
            "M6 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M4 12l2 0",
            "M10 12l10 0",
            "M15 18a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M4 18l11 0",
            "M19 18l1 0",
        )
    }
    // palette
    val Palette by lazy {
        icon(
            "Palette",
            "M12 21a9 9 0 0 1 0 -18c4.97 0 9 3.582 9 8c0 1.06 -.474 2.078 -1.318 2.828c-.844 .75 -1.989 1.172 -3.182 1.172h-2.5a2 2 0 0 0 -1 3.75a1.3 1.3 0 0 1 -1 2.25",
            "M7.5 10.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
            "M11.5 7.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
            "M15.5 10.5a1 1 0 1 0 2 0a1 1 0 1 0 -2 0",
        )
    }
    // world
    val Language by lazy {
        icon(
            "Language",
            "M3 12a9 9 0 1 0 18 0a9 9 0 0 0 -18 0",
            "M3.6 9h16.8",
            "M3.6 15h16.8",
            "M11.5 3a17 17 0 0 0 0 18",
            "M12.5 3a17 17 0 0 1 0 18",
        )
    }
}
