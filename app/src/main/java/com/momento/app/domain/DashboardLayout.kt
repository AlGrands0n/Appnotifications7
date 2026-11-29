package com.momento.app.domain

/** The customizable parts of the dashboard. The header and permission banner are always shown. */
enum class DashboardSection(val key: String) {
    NEXT_UP("next"),
    STATS("stats"),
    WEEK("week"),
    SUMMARY("summary"),
    TODAY("today"),
    OVERDUE("overdue"),
    IMPORTANT("important"),
    RECENT("recent");

    companion object {
        fun fromKey(key: String): DashboardSection? = values().firstOrNull { it.key == key }
    }
}

/**
 * Section order and visibility. Stored as comma-separated keys so unknown keys
 * from a future version are ignored and new sections appear at the end.
 */
data class DashboardLayout(
    val order: List<DashboardSection> = DashboardSection.values().toList(),
    val hidden: Set<DashboardSection> = emptySet(),
) {
    fun visible(): List<DashboardSection> = order.filterNot { it in hidden }

    fun toggle(section: DashboardSection): DashboardLayout =
        copy(hidden = if (section in hidden) hidden - section else hidden + section)

    /** Moves [section] one place up (negative) or down (positive). Stays put at the ends. */
    fun move(section: DashboardSection, delta: Int): DashboardLayout {
        val from = order.indexOf(section)
        val to = (from + delta).coerceIn(0, order.lastIndex)
        if (from < 0 || from == to) return this
        val next = order.toMutableList()
        next.removeAt(from)
        next.add(to, section)
        return copy(order = next)
    }

    fun encodeOrder(): String = order.joinToString(",") { it.key }

    fun encodeHidden(): String = hidden.joinToString(",") { it.key }

    companion object {
        val DEFAULT = DashboardLayout()

        /** Rebuilds a layout from stored text, tolerating unknown keys, duplicates and missing sections. */
        fun decode(order: String?, hidden: String?): DashboardLayout {
            val stored = order.orEmpty().split(",").map { it.trim() }
                .mapNotNull { DashboardSection.fromKey(it) }
                .distinct()
            val complete = stored + DashboardSection.values().filterNot { it in stored }
            val hiddenSet = hidden.orEmpty().split(",").map { it.trim() }
                .mapNotNull { DashboardSection.fromKey(it) }
                .toSet()
            return DashboardLayout(order = complete, hidden = hiddenSet)
        }
    }
}
