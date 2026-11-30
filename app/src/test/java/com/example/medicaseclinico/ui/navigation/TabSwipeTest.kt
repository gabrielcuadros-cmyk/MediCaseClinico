package com.example.medicaseclinico.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TabSwipeTest {

    private val all = TopLevelDestination.entries

    @Test
    fun `deslizar a la izquierda va a la siguiente pestana`() {
        assertEquals(TopLevelDestination.TEMPERATURE, adjacentTab(TopLevelDestination.HOME, all, swipeLeft = true))
    }

    @Test
    fun `deslizar a la derecha va a la anterior`() {
        assertEquals(TopLevelDestination.MAP, adjacentTab(TopLevelDestination.ALERTS, all, swipeLeft = false))
    }

    @Test
    fun `en los extremos no se sale de la barra`() {
        assertNull(adjacentTab(TopLevelDestination.HOME, all, swipeLeft = false))
        assertNull(adjacentTab(TopLevelDestination.SECURITY, all, swipeLeft = true))
    }

    @Test
    fun `se saltan las pestanas que la cuenta no ve`() {
        val withoutTemp = listOf(TopLevelDestination.HOME, TopLevelDestination.MAP, TopLevelDestination.ALERTS)

        assertEquals(TopLevelDestination.MAP, adjacentTab(TopLevelDestination.HOME, withoutTemp, swipeLeft = true))
    }

    @Test
    fun `una pestana que no esta visible no lleva a ninguna parte`() {
        val visible = listOf(TopLevelDestination.HOME, TopLevelDestination.ALERTS)

        assertNull(adjacentTab(TopLevelDestination.MAP, visible, swipeLeft = true))
    }
}
