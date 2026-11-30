package com.example.medicaseclinico.ui.screens.dashboard.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medicaseclinico.domain.model.TemperatureGauge
import com.example.medicaseclinico.ui.theme.MediCaseTheme

private val TrackHeight = 8.dp
private val MarkerRadius = 8.dp
private val MarkerBorder = 3.dp

/**
 * Barra que muestra dónde está la temperatura respecto al rango seguro: la franja verde es
 * el rango, los extremos en rojo tenue son lo que queda fuera, y la bolita se desliza con un
 * rebote suave cuando llega una lectura nueva.
 *
 * Es decorativa para los lectores de pantalla (la tarjeta ya dice el valor y el estado) y no
 * transmite nada solo con color: lo importante sigue en el número y la insignia.
 *
 * @param accent color del estado actual, para la bolita.
 */
@Composable
fun TemperatureGaugeBar(
    celsius: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val position by animateFloatAsState(
        targetValue = TemperatureGauge.position(celsius),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "gaugePosition"
    )
    val status = MediCaseTheme.statusColors
    val outside = status.critical.copy(alpha = 0.22f)
    val inside = status.safe.copy(alpha = 0.45f)
    val markerBorder = MaterialTheme.colorScheme.surface

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(MarkerRadius * 2 + 4.dp)
    ) {
        val trackHeight = TrackHeight.toPx()
        val top = (size.height - trackHeight) / 2f
        val corner = CornerRadius(trackHeight / 2f)

        drawRoundRect(
            color = outside,
            topLeft = Offset(0f, top),
            size = Size(size.width, trackHeight),
            cornerRadius = corner
        )
        drawRoundRect(
            color = inside,
            topLeft = Offset(size.width * TemperatureGauge.SAFE_START, top),
            size = Size(size.width * (TemperatureGauge.SAFE_END - TemperatureGauge.SAFE_START), trackHeight),
            cornerRadius = corner
        )

        // La bolita no se sale de la barra aunque la temperatura esté en un extremo.
        val radius = MarkerRadius.toPx()
        val centerX = (size.width * position).coerceIn(radius, size.width - radius)
        val center = Offset(centerX, size.height / 2f)
        drawCircle(color = markerBorder, radius = radius, center = center)
        drawCircle(color = accent, radius = radius - MarkerBorder.toPx(), center = center)
    }
}

@Preview(showBackground = true)
@Composable
private fun TemperatureGaugeBarPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(modifier = Modifier.padding(16.dp)) {
                TemperatureGaugeBar(celsius = 27f, accent = MediCaseTheme.statusColors.safe)
            }
        }
    }
}
