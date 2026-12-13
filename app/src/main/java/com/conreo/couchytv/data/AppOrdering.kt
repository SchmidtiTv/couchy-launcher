package com.conreo.couchytv.data

import androidx.compose.runtime.Immutable

typealias ConfigEdit = (LauncherConfig) -> LauncherConfig

typealias Section = Pair<CategoryCfg, List<AppEntry>>

@Immutable
class AppArrangement(val config: LauncherConfig, val apps: List<AppEntry>) {

    val sections: List<Section> =
        AppRepository.categorize(apps, config).filter { it.second.isNotEmpty() }

    val dock: List<AppEntry> = sections.flatMap { it.second }.distinctBy { it.pkg }

    fun move(pkg: String, dx: Int, dy: Int, gridCols: Int, dockCols: Int): ConfigEdit? = when {
        config.layout == LAYOUT_DOCK -> moveInDock(pkg, dx + dy * dockCols)
        dx != 0 -> moveWithinSection(pkg, dx)
        config.layout == LAYOUT_GRID -> moveInGrid(pkg, dy, gridCols)
        else -> moveToAdjacentSection(pkg, dy)
    }

    private data class Position(val section: Int, val apps: List<AppEntry>, val index: Int)

    private fun find(pkg: String): Position? {
        sections.forEachIndexed { s, (_, list) ->
            val i = list.indexOfFirst { it.pkg == pkg }
            if (i >= 0) return Position(s, list, i)
        }
        return null
    }

    private fun moveWithinSection(pkg: String, delta: Int): ConfigEdit? {
        val (s, list, i) = find(pkg) ?: return null
        val j = i + delta
        if (j !in list.indices) return null
        val id = sections[s].first.id
        val order = list.map { it.pkg }.toMutableList().apply { this[i] = this[j].also { this[j] = this[i] } }
        return { it.copy(order = it.order + (id to order)) }
    }

    private fun reorder(s: Int, list: List<AppEntry>, from: Int, to: Int): ConfigEdit? {
        if (from == to) return null
        val id = sections[s].first.id
        val order = list.map { it.pkg }.toMutableList()
        val moved = order.removeAt(from)
        order.add(to.coerceIn(0, order.size), moved)
        return { it.copy(order = it.order + (id to order)) }
    }

    private fun moveToAdjacentSection(pkg: String, delta: Int): ConfigEdit? {
        val (s, list, i) = find(pkg) ?: return null
        val target = s + delta
        if (target !in sections.indices) return null
        val app = apps.firstOrNull { it.pkg == pkg } ?: return null
        val sourceId = sections[s].first.id
        val targetId = sections[target].first.id
        val targetList = sections[target].second
        if (targetList.any { it.pkg == pkg }) return null
        val targetOrder = targetList.map { it.pkg }.toMutableList().apply { add(i.coerceAtMost(size), pkg) }
        val sourceOrder = list.map { it.pkg }.filter { it != pkg }
        return { cfg ->
            val current = AppRepository.sectionsOf(app, cfg)
            cfg.copy(
                sections = cfg.sections + (pkg to (current - sourceId + targetId)),
                order = cfg.order + (sourceId to sourceOrder) + (targetId to targetOrder),
            )
        }
    }

    private fun moveInGrid(pkg: String, delta: Int, cols: Int): ConfigEdit? {
        val (s, list, i) = find(pkg) ?: return null
        return if (delta < 0) {
            if (i < cols) moveToAdjacentSection(pkg, -1) else reorder(s, list, i, i - cols)
        } else {
            val lastRowStart = ((list.size - 1) / cols) * cols
            if (i >= lastRowStart) moveToAdjacentSection(pkg, 1)
            else reorder(s, list, i, minOf(i + cols, list.size - 1))
        }
    }

    private fun moveInDock(pkg: String, delta: Int): ConfigEdit? {
        val from = dock.indexOfFirst { it.pkg == pkg }
        if (from < 0) return null
        val to = from + delta
        if (to !in dock.indices) return null
        val flat = dock.map { it.pkg }.toMutableList().apply {
            removeAt(from)
            add(to, pkg)
        }
        val sectionIds = config.categories.map { it.id }
        fun dockSectionOf(p: String): String {
            val app = apps.firstOrNull { it.pkg == p } ?: return sectionIds.last()
            val member = AppRepository.sectionsOf(app, config)
            return sectionIds.firstOrNull { it in member } ?: sectionIds.last()
        }
        val sourceId = dockSectionOf(pkg)
        val targetId = flat.getOrNull(to - 1)?.let(::dockSectionOf)
            ?: flat.getOrNull(to + 1)?.let(::dockSectionOf)
            ?: sourceId
        val movedApp = apps.firstOrNull { it.pkg == pkg }
        val sectionOf = { p: String -> if (p == pkg) targetId else dockSectionOf(p) }
        return { cfg ->
            val sections = if (movedApp != null && sourceId != targetId) {
                val current = AppRepository.sectionsOf(movedApp, cfg)
                cfg.sections + (pkg to (current - sourceId + targetId))
            } else cfg.sections
            val order = cfg.order.toMutableMap()
            for (id in sectionIds) {
                val shown = flat.filter { sectionOf(it) == id }
                if (shown.isEmpty()) continue
                order[id] = shown + cfg.order[id].orEmpty().filter { it !in shown }
            }
            cfg.copy(sections = sections, order = order)
        }
    }
}

fun LauncherConfig.withNewApps(installed: Set<String>): LauncherConfig {
    if (knownApps.isEmpty()) return copy(knownApps = installed)
    if (installed == knownApps) return this
    val firstSection = categories.first().id
    val added = installed - knownApps
    return copy(knownApps = installed, sections = sections + added.associateWith { setOf(firstSection) })
}

fun LauncherConfig.withHiddenToggled(pkg: String): LauncherConfig =
    copy(hidden = if (pkg in hidden) hidden - pkg else hidden + pkg)
