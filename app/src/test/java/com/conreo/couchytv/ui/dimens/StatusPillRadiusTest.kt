package com.conreo.couchytv.ui.dimens

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class StatusPillRadiusTest {
    @Test fun defaultMirrorsTheDockPanel() {
        CORNER_RADII.forEach { icon -> assertEquals(dockPanelRadius(icon), statusPillRadius(0, icon)) }
    }
    @Test fun fixedStepsIgnoreTheIconRoundness() {
        CORNER_RADII.forEachIndexed { i, r ->
            assertEquals(r, statusPillRadius(i + 1, 0.dp))
            assertEquals(r, statusPillRadius(i + 1, 28.dp))
        }
    }
}
