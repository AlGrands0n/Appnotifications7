package com.momento.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardLayoutTest {

    @Test
    fun blankStorageGivesTheDefaultLayout() {
        assertEquals(DashboardLayout.DEFAULT, DashboardLayout.decode(null, null))
        assertEquals(DashboardLayout.DEFAULT, DashboardLayout.decode("", ""))
    }

    @Test
    fun unknownAndDuplicateKeysAreIgnoredAndMissingSectionsAppended() {
        val layout = DashboardLayout.decode("overdue,bogus,next,overdue", "stats,nope")

        assertEquals(DashboardSection.OVERDUE, layout.order[0])
        assertEquals(DashboardSection.NEXT_UP, layout.order[1])
        assertEquals(DashboardSection.values().size, layout.order.size)
        assertEquals(DashboardSection.values().toSet(), layout.order.toSet())
        assertEquals(setOf(DashboardSection.STATS), layout.hidden)
    }

    @Test
    fun toggleHidesAndShowsASection() {
        val hidden = DashboardLayout.DEFAULT.toggle(DashboardSection.WEEK)
        assertFalse(DashboardSection.WEEK in hidden.visible())
        val shown = hidden.toggle(DashboardSection.WEEK)
        assertTrue(DashboardSection.WEEK in shown.visible())
        assertEquals(DashboardLayout.DEFAULT, shown)
    }

    @Test
    fun moveSwapsNeighboursAndStopsAtTheEnds() {
        val first = DashboardSection.values().first()
        val second = DashboardSection.values()[1]
        val moved = DashboardLayout.DEFAULT.move(second, -1)
        assertEquals(second, moved.order[0])
        assertEquals(first, moved.order[1])

        assertEquals(DashboardLayout.DEFAULT, DashboardLayout.DEFAULT.move(first, -1))
        val last = DashboardSection.values().last()
        assertEquals(DashboardLayout.DEFAULT, DashboardLayout.DEFAULT.move(last, 1))
    }

    @Test
    fun encodingRoundTrips() {
        val custom = DashboardLayout.DEFAULT
            .move(DashboardSection.RECENT, -3)
            .toggle(DashboardSection.STATS)
            .toggle(DashboardSection.TODAY)
        val restored = DashboardLayout.decode(custom.encodeOrder(), custom.encodeHidden())
        assertEquals(custom.order, restored.order)
        assertEquals(custom.hidden, restored.hidden)
    }
}
