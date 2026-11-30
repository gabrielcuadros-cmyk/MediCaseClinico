package com.example.medicaseclinico.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class NavTransitionsTest {

    private val home = TopLevelDestination.HOME.route
    private val map = TopLevelDestination.MAP.route
    private val alerts = TopLevelDestination.ALERTS.route

    @Test
    fun `ir a una pestana de la derecha va hacia delante`() {
        assertEquals(NavMotion.TAB_FORWARD, navMotion(home, map, isPop = false))
        assertEquals(NavMotion.TAB_FORWARD, navMotion(map, alerts, isPop = false))
    }

    @Test
    fun `ir a una pestana de la izquierda va hacia atras`() {
        assertEquals(NavMotion.TAB_BACKWARD, navMotion(alerts, home, isPop = false))
    }

    @Test
    fun `tocar la pestana actual solo desvanece`() {
        assertEquals(NavMotion.NONE, navMotion(map, map, isPop = false))
    }

    @Test
    fun `entrar a una pantalla secundaria empuja desde la derecha`() {
        assertEquals(NavMotion.DEEPER, navMotion(map, SecondaryRoutes.GEOFENCE_CONFIG, isPop = false))
        assertEquals(NavMotion.DEEPER, navMotion(TopLevelDestination.SECURITY.route, SecondaryRoutes.ADD_USER, false))
    }

    @Test
    fun `volver de una pantalla secundaria hace el movimiento inverso`() {
        assertEquals(NavMotion.SHALLOWER, navMotion(SecondaryRoutes.GEOFENCE_CONFIG, map, isPop = true))
    }

    @Test
    fun `rutas desconocidas no inventan direccion`() {
        assertEquals(NavMotion.NONE, navMotion(null, map, isPop = false))
        assertEquals(NavMotion.NONE, navMotion(map, null, isPop = true))
    }
}
