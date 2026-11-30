package com.example.medicaseclinico.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry

/**
 * Hacia dónde "se mueve" la app al cambiar de pantalla. Decide la animación: las pestañas
 * se deslizan hacia el lado en que están en la barra inferior, y entrar a una pantalla
 * secundaria la empuja desde la derecha, como en el resto de Android.
 */
internal enum class NavMotion {
    /** De una pestaña a otra que está a su derecha en la barra inferior. */
    TAB_FORWARD,

    /** De una pestaña a otra que está a su izquierda. */
    TAB_BACKWARD,

    /** Entrar a una pantalla secundaria. */
    DEEPER,

    /** Volver de una pantalla secundaria. */
    SHALLOWER,

    /** Misma pestaña o rutas desconocidas: solo se desvanece. */
    NONE
}

private val tabRoutes = TopLevelDestination.entries.map { it.route }

/**
 * Decide el movimiento entre dos rutas. Es una función pura, sin Compose, para poder probar
 * en la JVM que Inicio→Mapa va hacia delante y Mapa→Inicio hacia atrás.
 *
 * @param isPop true si se llegó a [to] volviendo atrás.
 */
internal fun navMotion(from: String?, to: String?, isPop: Boolean): NavMotion {
    val fromIndex = tabRoutes.indexOf(from)
    val toIndex = tabRoutes.indexOf(to)
    return when {
        fromIndex >= 0 && toIndex >= 0 -> when {
            toIndex > fromIndex -> NavMotion.TAB_FORWARD
            toIndex < fromIndex -> NavMotion.TAB_BACKWARD
            else -> NavMotion.NONE
        }
        from == null || to == null -> NavMotion.NONE
        isPop -> NavMotion.SHALLOWER
        else -> NavMotion.DEEPER
    }
}

private const val MOTION_MS = 320
private const val FADE_OUT_MS = 180
private const val ENTER_SCALE = 0.92f
private const val EXIT_SCALE = 0.96f

/** Animaciones de entrada y salida del `NavHost`, según [navMotion]. */
internal object NavTransitions {

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        enterFor(navMotion(initialState.destination.route, targetState.destination.route, isPop = false))
    }

    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        exitFor(navMotion(initialState.destination.route, targetState.destination.route, isPop = false))
    }

    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        enterFor(navMotion(initialState.destination.route, targetState.destination.route, isPop = true))
    }

    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        exitFor(navMotion(initialState.destination.route, targetState.destination.route, isPop = true))
    }

    private fun slideIn(divisor: Int, fromEnd: Boolean): EnterTransition =
        slideInHorizontally(tween(MOTION_MS, easing = FastOutSlowInEasing)) { width ->
            if (fromEnd) width / divisor else -width / divisor
        } + fadeIn(tween(MOTION_MS, easing = FastOutSlowInEasing)) +
            scaleIn(tween(MOTION_MS, easing = FastOutSlowInEasing), initialScale = ENTER_SCALE)

    private fun slideOut(divisor: Int, towardsStart: Boolean): ExitTransition =
        slideOutHorizontally(tween(MOTION_MS, easing = FastOutSlowInEasing)) { width ->
            if (towardsStart) -width / divisor else width / divisor
        } + fadeOut(tween(FADE_OUT_MS)) +
            scaleOut(tween(MOTION_MS, easing = FastOutSlowInEasing), targetScale = EXIT_SCALE)

    private fun enterFor(motion: NavMotion): EnterTransition = when (motion) {
        NavMotion.TAB_FORWARD -> slideIn(divisor = 5, fromEnd = true)
        NavMotion.TAB_BACKWARD -> slideIn(divisor = 5, fromEnd = false)
        NavMotion.DEEPER -> slideIn(divisor = 3, fromEnd = true)
        NavMotion.SHALLOWER -> slideIn(divisor = 6, fromEnd = false)
        NavMotion.NONE -> fadeIn(tween(FADE_OUT_MS))
    }

    private fun exitFor(motion: NavMotion): ExitTransition = when (motion) {
        NavMotion.TAB_FORWARD -> slideOut(divisor = 5, towardsStart = true)
        NavMotion.TAB_BACKWARD -> slideOut(divisor = 5, towardsStart = false)
        NavMotion.DEEPER -> slideOut(divisor = 6, towardsStart = true)
        NavMotion.SHALLOWER -> slideOut(divisor = 3, towardsStart = false)
        NavMotion.NONE -> fadeOut(tween(FADE_OUT_MS))
    }
}
