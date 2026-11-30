package com.example.medicaseclinico.ui.navigation

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Cuánto hay que arrastrar el dedo para que cuente como "pasar de pestaña". */
private val SWIPE_DISTANCE = 180.dp

/**
 * La pestaña a la que lleva un deslizamiento: hacia la izquierda va a la siguiente de la barra
 * inferior y hacia la derecha a la anterior, igual que pasar páginas.
 *
 * Es una función pura para probar en la JVM que no se sale por los extremos y que respeta las
 * pestañas que ve la cuenta (un invitado sin permiso no ve Temp o Mapa y no se detiene en ellas).
 *
 * @param swipeLeft true si el dedo fue hacia la izquierda.
 * @return la pestaña destino, o null si no hay (extremo de la barra o pestaña desconocida).
 */
fun adjacentTab(
    current: TopLevelDestination,
    visible: List<TopLevelDestination>,
    swipeLeft: Boolean
): TopLevelDestination? {
    val index = visible.indexOf(current)
    if (index < 0) return null
    return visible.getOrNull(if (swipeLeft) index + 1 else index - 1)
}

/**
 * Deja pasar de pestaña arrastrando la pantalla hacia los lados, además de tocar la barra.
 *
 * Solo actúa si el gesto no lo usó antes un elemento de dentro (el mapa, la fila de filtros, un
 * deslizador): esos conservan su arrastre y no hay choque. Se ignora si la pantalla actual no es
 * una pestaña (en una pantalla secundaria el gesto no cambia de pestaña).
 */
@Composable
fun Modifier.swipeBetweenTabs(
    current: TopLevelDestination?,
    visible: List<TopLevelDestination>,
    onNavigate: (TopLevelDestination) -> Unit
): Modifier {
    val threshold = with(LocalDensity.current) { SWIPE_DISTANCE.toPx() }
    return pointerInput(current, visible) {
        if (current == null) return@pointerInput
        var dragged = 0f
        detectHorizontalDragGestures(
            onDragStart = { dragged = 0f },
            onDragCancel = { dragged = 0f },
            onDragEnd = {
                if (abs(dragged) >= threshold) {
                    adjacentTab(current, visible, swipeLeft = dragged < 0f)?.let(onNavigate)
                }
                dragged = 0f
            },
            onHorizontalDrag = { _, amount -> dragged += amount }
        )
    }
}
