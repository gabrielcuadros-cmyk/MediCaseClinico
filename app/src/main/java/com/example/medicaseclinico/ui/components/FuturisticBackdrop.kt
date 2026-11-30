package com.example.medicaseclinico.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.example.medicaseclinico.ui.theme.CrimsonGlow
import com.example.medicaseclinico.ui.theme.NightBackground
import com.example.medicaseclinico.ui.theme.RoseBackground
import kotlin.math.cos
import kotlin.math.sin

/**
 * Fondo de toda la app: un degradado casi blanco (claro) o burdeos casi negro (oscuro) con
 * dos resplandores carmesí que se desplazan despacio y una cuadrícula tenue de "pantalla
 * técnica". Es lo que da el aire futurista; las pantallas son transparentes y se apoyan en él.
 *
 * Solo se anima el dibujo del `Canvas` (sin recomponer nada), así que cuesta muy poco.
 */
@Composable
fun FuturisticBackdrop(modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val base = if (isDark) NightBackground else RoseBackground
    val glowAlpha = if (isDark) 0.30f else 0.20f
    val gridColor = CrimsonGlow.copy(alpha = if (isDark) 0.07f else 0.06f)

    val transition = rememberInfiniteTransition(label = "backdrop")
    val phaseA by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(26_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phaseA"
    )
    val phaseB by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(34_000, easing = LinearEasing), RepeatMode.Restart),
        label = "phaseB"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = base)

        val w = size.width
        val h = size.height
        // Resplandor grande arriba a la derecha.
        val a = Offset(w * (0.85f + 0.10f * cos(phaseA)), h * (0.08f + 0.05f * sin(phaseA)))
        drawCircle(
            brush = Brush.radialGradient(listOf(CrimsonGlow.copy(alpha = glowAlpha), Color.Transparent), a, w * 0.85f),
            radius = w * 0.85f,
            center = a
        )
        // Resplandor más suave abajo a la izquierda.
        val b = Offset(w * (0.10f + 0.12f * sin(phaseB)), h * (0.92f + 0.04f * cos(phaseB)))
        drawCircle(
            brush = Brush.radialGradient(
                listOf(CrimsonGlow.copy(alpha = glowAlpha * 0.7f), Color.Transparent), b, w * 0.9f
            ),
            radius = w * 0.9f,
            center = b
        )

        // Cuadrícula tenue.
        val step = 44.dp.toPx()
        var x = 0f
        while (x < w) {
            drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            x += step
        }
        var y = 0f
        while (y < h) {
            drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            y += step
        }
    }
}
