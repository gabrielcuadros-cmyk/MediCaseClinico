package com.example.medicaseclinico.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import kotlinx.coroutines.delay

/**
 * Entrada en cascada: el elemento aparece subiendo un poco, creciendo y ganando opacidad,
 * una sola vez al mostrarse la pantalla. Cada uno espera según su altura en la pantalla, así
 * las tarjetas de una lista entran de arriba hacia abajo sin que nadie tenga que numerarlas.
 *
 * Es solo presentación: no cambia el tamaño ni la posición final del elemento.
 */
fun Modifier.cascadeEntrance(): Modifier = composed {
    val progress = remember { Animatable(0f) }
    var startDelayMs by remember { mutableLongStateOf(NOT_MEASURED) }

    LaunchedEffect(startDelayMs) {
        if (startDelayMs == NOT_MEASURED) return@LaunchedEffect
        delay(startDelayMs)
        progress.animateTo(1f, tween(durationMillis = ENTRANCE_MS, easing = FastOutSlowInEasing))
    }

    this
        .onGloballyPositioned { coordinates ->
            if (startDelayMs == NOT_MEASURED) {
                startDelayMs = (coordinates.positionInRoot().y / PIXELS_PER_MS).toLong().coerceIn(0L, MAX_DELAY_MS)
            }
        }
        .graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * RISE_PX
            val scale = INITIAL_SCALE + (1f - INITIAL_SCALE) * p
            scaleX = scale
            scaleY = scale
        }
}

private const val NOT_MEASURED = -1L
private const val ENTRANCE_MS = 520
private const val MAX_DELAY_MS = 650L
private const val PIXELS_PER_MS = 3.2f
private const val RISE_PX = 90f
private const val INITIAL_SCALE = 0.95f
