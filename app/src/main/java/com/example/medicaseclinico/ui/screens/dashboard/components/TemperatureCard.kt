package com.example.medicaseclinico.ui.screens.dashboard.components

import com.example.medicaseclinico.ui.theme.FuturisticCardShape
import com.example.medicaseclinico.ui.components.GlowIcon
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.medicaseclinico.R
import com.example.medicaseclinico.ui.components.cascadeEntrance
import com.example.medicaseclinico.domain.model.RelativeTime
import com.example.medicaseclinico.domain.model.TemperatureStatus
import com.example.medicaseclinico.ui.components.relativeTimeLabel
import com.example.medicaseclinico.ui.theme.MediCaseStatusColors
import com.example.medicaseclinico.ui.theme.MediCaseTheme

/**
 * Tarjeta central del Dashboard con la temperatura de la insulina.
 *
 * Sin lógica de negocio: la clasificación (SAFE / WARNING / CRITICAL) llega
 * ya calculada desde el DashboardViewModel. Aquí solo se elige el color.
 *
 * @param temperatureCelsius última lectura real guardada en Room.
 * @param status clasificación clínica calculada con TemperatureStatus.fromCelsius().
 * @param isLiveData false si el estuche está desconectado: se avisa que el valor es la última lectura guardada y no una medición en vivo.
 * @param outdatedElapsed antigüedad de la lectura si ya está desactualizada: el valor se atenúa y pierde la insignia, porque un "CRÍTICO" de hace días no describe la insulina de ahora. null si sigue vigente.
 */
@Composable
fun TemperatureCard(
    temperatureCelsius: Float,
    status: TemperatureStatus,
    isLiveData: Boolean,
    outdatedElapsed: RelativeTime?,
    modifier: Modifier = Modifier
) {
    val style = status.cardStyle(MediCaseTheme.statusColors)
    val isOutdated = outdatedElapsed != null
    // Transiciones suaves al cambiar de estado (p. ej. SAFE → CRITICAL).
    val accentColor by animateColorAsState(
        targetValue = if (isOutdated) MaterialTheme.colorScheme.onSurfaceVariant else style.accent,
        label = "tempAccent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (status == TemperatureStatus.SAFE || isOutdated) {
            MaterialTheme.colorScheme.outline
        } else {
            style.accent
        },
        label = "tempBorder"
    )
    // En vivo, un destello recorre el borde de la tarjeta: se nota que los datos están llegando.
    val shimmer by rememberInfiniteTransition(label = "tempBorderShimmer").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = SHIMMER_MS, easing = LinearEasing)),
        label = "tempShimmer"
    )
    val borderBrush: Brush = if (isLiveData && !isOutdated) {
        val travel = shimmer * SHIMMER_TRAVEL_PX
        Brush.linearGradient(
            colors = listOf(borderColor.copy(alpha = 0.25f), borderColor, borderColor.copy(alpha = 0.25f)),
            start = Offset(travel - SHIMMER_TRAVEL_PX / 2f, 0f),
            end = Offset(travel, SHIMMER_TRAVEL_PX / 3f),
            tileMode = TileMode.Mirror
        )
    } else {
        SolidColor(borderColor)
    }
    val borderWidth by animateDpAsState(
        targetValue = if (status == TemperatureStatus.CRITICAL && !isOutdated) 2.dp else 1.dp,
        label = "tempBorderWidth"
    )

    // Un tinte suave del color del estado en la parte de arriba de la tarjeta: se nota de un
    // vistazo, sin recurrir solo al color (la insignia y el número siguen diciendo lo mismo).
    val tint by animateColorAsState(
        targetValue = if (isOutdated) Color.Transparent else style.container.copy(alpha = TINT_ALPHA),
        label = "tempTint"
    )
    // El valor "corre" hasta la lectura nueva en lugar de saltar.
    val displayedTemperature by animateFloatAsState(
        targetValue = temperatureCelsius,
        animationSpec = tween(durationMillis = VALUE_ANIMATION_MS),
        label = "tempValue"
    )

    val temperatureText = stringResource(R.string.temperature_value, temperatureCelsius)
    val statusText = stringResource(style.labelRes)
    // En medio de la frase: "Lectura de hace 4 días".
    val outdatedText = outdatedElapsed?.let { relativeTimeLabel(it).replaceFirstChar(Char::lowercase) }
    val accessibilityText = if (outdatedText != null) {
        stringResource(
            R.string.temperature_card_outdated_content_description,
            temperatureText,
            outdatedText
        )
    } else {
        stringResource(
            R.string.temperature_card_content_description,
            temperatureText,
            statusText
        )
    }

    Card(
        modifier = modifier
            .cascadeEntrance()
            .fillMaxWidth()
            // Un único anuncio claro para TalkBack en lugar de leer pieza por pieza.
            .clearAndSetSemantics { contentDescription = accessibilityText },
        shape = FuturisticCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = GLASS_ALPHA)),
        border = BorderStroke(borderWidth, borderBrush),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .background(Brush.verticalGradient(listOf(tint, Color.Transparent)))
                .padding(20.dp)
        ) {
            // --- Fila superior: ícono + título + insignia de estado ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlowIcon(icon = Icons.Outlined.DeviceThermostat, size = 40.dp, tint = accentColor)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.temperature_card_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (isLiveData && !isOutdated) {
                    LiveIndicator(color = accentColor)
                    Spacer(modifier = Modifier.width(8.dp))
                }
                if (!isOutdated) {
                    StatusBadge(
                        text = statusText,
                        contentColor = accentColor,
                        containerColor = style.container
                    )
                }
            }

            Spacer(modifier = Modifier.padding(top = 16.dp))

            // --- Fila inferior: valor gigante + rango óptimo ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.temperature_value, displayedTemperature),
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor,
                    lineHeight = 52.sp
                )
                Text(
                    text = stringResource(
                        R.string.temperature_optimal_range,
                        TemperatureStatus.MIN_SAFE_CELSIUS,
                        TemperatureStatus.MAX_SAFE_CELSIUS
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // --- Dónde está la temperatura dentro del rango seguro ---
            if (!isOutdated) {
                Spacer(modifier = Modifier.padding(top = 12.dp))
                TemperatureGaugeBar(celsius = temperatureCelsius, accent = accentColor)
            }

            // --- Aviso cuando el valor no es en vivo ---
            if (!isLiveData) {
                Spacer(modifier = Modifier.padding(top = 12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (outdatedText != null) {
                            stringResource(R.string.temperature_outdated, outdatedText)
                        } else {
                            stringResource(R.string.temperature_not_live)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * "EN VIVO": un punto que late junto a la palabra, solo cuando el estuche está enviando
 * datos ahora. El texto lleva el significado; el latido solo lo hace evidente.
 */
@Composable
private fun LiveIndicator(color: Color) {
    val transition = rememberInfiniteTransition(label = "liveDot")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = LIVE_PULSE_MS),
            repeatMode = RepeatMode.Reverse
        ),
        label = "livePulse"
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .graphicsLayer {
                    alpha = pulse
                    scaleX = 0.75f + 0.25f * pulse
                    scaleY = 0.75f + 0.25f * pulse
                }
                .background(color, CircleShape)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.temperature_live_indicator),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

private const val TINT_ALPHA = 0.5f

/** Opacidad de las tarjetas "de cristal": deja ver un poco el fondo animado. */
private const val GLASS_ALPHA = 0.9f
private const val SHIMMER_MS = 3_200
private const val SHIMMER_TRAVEL_PX = 1_400f
private const val VALUE_ANIMATION_MS = 700
private const val LIVE_PULSE_MS = 900

/** Insignia en mayúsculas: "SEGURO", "PRECAUCIÓN" o "CRÍTICO". */
@Composable
private fun StatusBadge(
    text: String,
    contentColor: Color,
    containerColor: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

// ------------------------------------------------------------------
//  Estilo por estado (capa UI: el enum de dominio no conoce colores)
// ------------------------------------------------------------------
private data class TemperatureCardStyle(
    val accent: Color,
    val container: Color,
    @get:StringRes val labelRes: Int
)

private fun TemperatureStatus.cardStyle(colors: MediCaseStatusColors): TemperatureCardStyle =
    when (this) {
        TemperatureStatus.SAFE -> TemperatureCardStyle(
            accent = colors.safe,
            container = colors.safeContainer,
            labelRes = R.string.temperature_status_safe
        )
        TemperatureStatus.WARNING -> TemperatureCardStyle(
            accent = colors.warning,
            container = colors.warningContainer,
            labelRes = R.string.temperature_status_warning
        )
        TemperatureStatus.CRITICAL -> TemperatureCardStyle(
            accent = colors.critical,
            container = colors.criticalContainer,
            labelRes = R.string.temperature_status_critical
        )
    }

// ------------------------------------------------------------------
//  Vistas previas
// ------------------------------------------------------------------
@Preview(showBackground = true, name = "Tarjeta - SAFE en vivo")
@Composable
private fun TemperatureCardSafePreview() {
    Surface(color = MaterialTheme.colorScheme.background) {
        TemperatureCard(
            temperatureCelsius = 4.2f,
            status = TemperatureStatus.SAFE,
            isLiveData = true,
            outdatedElapsed = null,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, name = "Tarjeta - CRITICAL sin conexión")
@Composable
private fun TemperatureCardCriticalPreview() {
    Surface(color = MaterialTheme.colorScheme.background) {
        TemperatureCard(
            temperatureCelsius = 8.4f,
            status = TemperatureStatus.CRITICAL,
            isLiveData = false,
            outdatedElapsed = null,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true, name = "Tarjeta - lectura desactualizada")
@Composable
private fun TemperatureCardOutdatedPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TemperatureCard(
                temperatureCelsius = 22.2f,
                status = TemperatureStatus.CRITICAL,
                isLiveData = false,
                outdatedElapsed = RelativeTime.Days(4),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}