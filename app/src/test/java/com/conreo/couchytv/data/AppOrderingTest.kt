package com.conreo.couchytv.data

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppOrderingTest {
    private fun app(pkg: String, category: String, installed: Long) =
        AppEntry(pkg, pkg, null, null, category, Color.Black, 0L, installed)

    private val apps = listOf(
        app("a1", "a", 1), app("a2", "a", 2), app("a3", "a", 3), app("a4", "a", 4), app("a5", "a", 5),
        app("b1", "b", 6), app("b2", "b", 7),
    )
    private val base = LauncherConfig(
        categories = listOf(CategoryCfg("a", "A"), CategoryCfg("b", "B")),
        setupDone = true,
    )

    private fun arrangement(layout: Int) = AppArrangement(base.copy(layout = layout), apps)

    private fun AppArrangement.after(pkg: String, dx: Int, dy: Int, cols: Int = 3): LauncherConfig {
        val edit = move(pkg, dx, dy, gridCols = cols, dockCols = cols)!!
        return edit(config)
    }

    private fun LauncherConfig.visible(): List<List<String>> =
        AppArrangement(this, apps).sections.map { (_, list) -> list.map { it.pkg } }

    @Test fun sectionsAndDockFollowInstallOrder() {
        val a = arrangement(LAYOUT_DOCK)
        assertEquals(listOf(listOf("a1", "a2", "a3", "a4", "a5"), listOf("b1", "b2")), base.visible())
        assertEquals(listOf("a1", "a2", "a3", "a4", "a5", "b1", "b2"), a.dock.map { it.pkg })
    }

    @Test fun carouselLeftRightSwapsWithinTheSection() {
        val cfg = arrangement(LAYOUT_CAROUSEL).after("a2", dx = 1, dy = 0)
        assertEquals(listOf("a1", "a3", "a2", "a4", "a5"), cfg.visible()[0])
    }

    @Test fun movesStopAtTheEdges() {
        val carousel = arrangement(LAYOUT_CAROUSEL)
        assertNull(carousel.move("a1", -1, 0, 3, 3))
        assertNull(carousel.move("b2", 1, 0, 3, 3))
        assertNull(carousel.move("a1", 0, -1, 3, 3))
        assertNull(arrangement(LAYOUT_DOCK).move("b2", 1, 0, 3, 3))
        assertNull(carousel.move("unknown", 1, 0, 3, 3))
    }

    @Test fun carouselDownMovesTheAppIntoTheNextSectionAtTheSameIndex() {
        val cfg = arrangement(LAYOUT_CAROUSEL).after("a2", dx = 0, dy = 1)
        assertEquals(listOf(listOf("a1", "a3", "a4", "a5"), listOf("b1", "a2", "b2")), cfg.visible())
        assertEquals(setOf("b"), cfg.sections["a2"])
    }

    @Test fun gridUpDownMovesByAFullRowInsideTheSection() {
        val grid = arrangement(LAYOUT_GRID)
        assertEquals(listOf("a2", "a3", "a4", "a1", "a5"), grid.after("a1", dx = 0, dy = 1).visible()[0])
        assertEquals(listOf("a1", "a5", "a2", "a3", "a4"), grid.after("a5", dx = 0, dy = -1).visible()[0])
    }

    @Test fun gridLeavesTheSectionPastItsFirstOrLastRow() {
        val grid = arrangement(LAYOUT_GRID)
        assertEquals(listOf("b1", "b2", "a4"), grid.after("a4", dx = 0, dy = 1).visible()[1])
        assertEquals(listOf("b1", "a1", "a2", "a3", "a4", "a5"), grid.after("b1", dx = 0, dy = -1).visible()[0])
    }

    @Test fun dockMovesAlongTheFlatRowAndRehomesAcrossSections() {
        val dock = arrangement(LAYOUT_DOCK)
        val right = dock.after("a2", dx = 1, dy = 0)
        assertEquals(listOf("a1", "a3", "a2", "a4", "a5", "b1", "b2"), AppArrangement(right, apps).dock.map { it.pkg })

        val crossed = dock.after("a5", dx = 1, dy = 0)
        assertEquals(setOf("b"), crossed.sections["a5"])
        assertEquals(listOf("a1", "a2", "a3", "a4", "b1", "a5", "b2"), AppArrangement(crossed, apps).dock.map { it.pkg })

        val down = dock.after("a1", dx = 0, dy = 1, cols = 3)
        assertEquals(listOf("a2", "a3", "a4", "a1", "a5", "b1", "b2"), AppArrangement(down, apps).dock.map { it.pkg })
    }

    @Test fun newAppsLandInTheFirstSection() {
        val seeded = base.withNewApps(setOf("a1", "b1"))
        assertEquals(setOf("a1", "b1"), seeded.knownApps)
        assertEquals(emptyMap<String, Set<String>>(), seeded.sections)

        val added = seeded.withNewApps(setOf("a1", "b1", "x"))
        assertEquals(setOf("a"), added.sections["x"])
        assertEquals(setOf("a1", "b1", "x"), added.knownApps)

        assertEquals(added, added.withNewApps(setOf("a1", "b1", "x")))
        assertEquals(setOf("a1"), added.withNewApps(setOf("a1")).knownApps)
    }
}
