package com.example.medicaseclinico.ui.screens.assistant.components

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch
import androidx.compose.ui.res.stringResource
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.medicaseclinico.R
import com.example.medicaseclinico.ui.theme.CrimsonGlow
import com.example.medicaseclinico.ui.theme.MediCaseTheme

/**
 * Estado de ánimo de LIVI, el asistente de MediCase: cada uno es una de las emociones del
 * diseño (feliz, pensando, alerta, cariño).
 */
enum class LiviMood(@param:DrawableRes val image: Int) {
    /** Contenta y lista para ayudar: su estado normal. */
    HAPPY(R.drawable.livi_happy),

    /** Preparando una respuesta. */
    THINKING(R.drawable.livi_think),

    /** Hay algo que mirar: temperatura fuera de rango o alertas sin ver. */
    ALERT(R.drawable.livi_alert),

    /** Acaba de ayudar: un gesto de cariño. */
    LOVE(R.drawable.livi_love)
}

/**
 * LIVI en pequeño: la cara del asistente en el botón flotante y en la cabecera del chat.
 *
 * Está viva: flota y se balancea un poco, su halo respira, cuando cambia de emoción da un
 * pequeño rebote, y mientras piensa un aro luminoso gira a su alrededor. Usa las ilustraciones
 * del diseño (no se dibuja con código), así que se ve igual en tema claro y oscuro.
 *
 * @param mood emoción a mostrar; si es null se elige sola: pensando si [isThinking], si no feliz.
 * @param contentDescription descripción para lectores de pantalla, o null si es decorativa.
 */
@Composable
fun AssistantAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    isThinking: Boolean = false,
    mood: LiviMood? = null,
    contentDescription: String? = null
) {
    val current = mood ?: if (isThinking) LiviMood.THINKING else LiviMood.HAPPY
    val transition = rememberInfiniteTransition(label = "livi")

    val bob by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val sway by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sway"
    )
    val glow by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = if (current == LiviMood.ALERT) 0.9f else 0.6f,
        animationSpec = infiniteRepeatable(
            tween(if (current == LiviMood.ALERT) 650 else 1800, easing = LinearEasing),
            RepeatMode.Reverse
        ),
        label = "glow"
    )
    val orbit by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (isThinking) 1200 else 7000, easing = LinearEasing)),
        label = "orbit"
    )

    // Rebote al cambiar de emoción: nace un poco más chica y recupera su tamaño con resorte.
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(current) {
        pop.snapTo(0.82f)
        pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
    }

    // Cada pocos segundos LIVI se menea un momento para llamar la atención, como una mascota.
    val wiggle = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(WIGGLE_EVERY_MS)
            wiggle.snapTo(0f)
            wiggle.animateTo(1f, tween(900, easing = LinearEasing))
        }
    }

    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }
    val ringAlpha by animateFloatAsState(if (isThinking) 1f else 0.35f, tween(300), label = "ringAlpha")

    Box(modifier = modifier.then(semanticsModifier).size(size)) {
        Canvas(modifier = Modifier.size(size)) {
            val s = this.size.minDimension
            // Halo: un resplandor carmesí detrás de LIVI.
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(CrimsonGlow.copy(alpha = glow * 0.55f), Color.Transparent),
                    center = Offset(s / 2, s / 2),
                    radius = s * 0.62f
                ),
                radius = s * 0.62f,
                center = Offset(s / 2, s / 2)
            )
            // Aro de energía: un arco con degradado que gira (más rápido mientras piensa).
            rotate(orbit, pivot = Offset(s / 2, s / 2)) {
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(Color.Transparent, CrimsonGlow.copy(alpha = ringAlpha), Color.Transparent),
                        center = Offset(s / 2, s / 2)
                    ),
                    startAngle = 0f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = Offset(s * 0.04f, s * 0.04f),
                    size = Size(s * 0.92f, s * 0.92f),
                    style = Stroke(width = s * 0.035f, cap = StrokeCap.Round)
                )
            }
        }
        Canvas(modifier = Modifier.size(size)) {
            // Mientras piensa, tres chispas orbitan a su alrededor.
            if (isThinking) {
                val s = this.size.minDimension
                for (i in 0 until 3) {
                    val angle = Math.toRadians((orbit * 2f + i * 120f).toDouble())
                    drawCircle(
                        color = CrimsonGlow,
                        radius = s * 0.035f,
                        center = Offset(
                            s / 2 + (s * 0.47f * kotlin.math.cos(angle)).toFloat(),
                            s / 2 + (s * 0.47f * kotlin.math.sin(angle)).toFloat()
                        )
                    )
                }
            }
        }
        Crossfade(
            targetState = current,
            animationSpec = tween(260),
            modifier = Modifier
                .size(size)
                .padding(size * 0.09f)
                .graphicsLayer {
                    translationY = bob * this.size.height * 0.025f
                    rotationZ = sway * 2.2f + kotlin.math.sin(wiggle.value * 6f * Math.PI.toFloat()) * 12f * (1f - wiggle.value)
                    scaleX = pop.value
                    scaleY = pop.value
                },
            label = "liviMood"
        ) { mood ->
            Image(
                painter = painterResource(mood.image),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(size)
            )
        }
    }
}

/**
 * LIVI en grande para la pantalla de bienvenida del chat: flota con suavidad sobre su base
 * luminosa, saludando con su holograma.
 */
private const val WIGGLE_EVERY_MS = 6_500L

@Composable
fun LiviHero(modifier: Modifier = Modifier, size: Dp = 200.dp) {
    val transition = rememberInfiniteTransition(label = "liviHero")
    val bob by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "heroBob"
    )
    val glow by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
        label = "heroGlow"
    )
    // Al tocarla: un salto con rebote y una ráfaga de destellos.
    val jump = remember { androidx.compose.animation.core.Animatable(0f) }
    val burst = remember { androidx.compose.animation.core.Animatable(1f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val wave = stringResource(R.string.assistant_hero_wave)

    Box(
        modifier = modifier
            .size(size)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = wave,
                role = Role.Button
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                scope.launch {
                    jump.snapTo(0f)
                    jump.animateTo(1f, tween(620, easing = FastOutSlowInEasing))
                }
                scope.launch {
                    burst.snapTo(0f)
                    burst.animateTo(1f, tween(1100, easing = LinearOutSlowInEasing))
                }
            }
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(CrimsonGlow.copy(alpha = glow), Color.Transparent),
                    center = Offset(w / 2, h * 0.55f),
                    radius = this.size.minDimension * 0.6f
                ),
                radius = this.size.minDimension * 0.6f,
                center = Offset(w / 2, h * 0.55f)
            )
            // Destellos que salen despedidos desde el pecho de LIVI y se desvanecen.
            val progress = burst.value
            if (progress < 1f) {
                for (i in 0 until BURST_PARTICLES) {
                    val angle = Math.toRadians((i * 360.0 / BURST_PARTICLES) + 18.0)
                    val distance = this.size.minDimension * (0.18f + 0.42f * progress)
                    drawCircle(
                        color = if (i % 2 == 0) CrimsonGlow else Color.White,
                        alpha = (1f - progress).coerceIn(0f, 1f),
                        radius = this.size.minDimension * 0.03f * (1.2f - 0.7f * progress),
                        center = Offset(
                            w / 2 + (distance * kotlin.math.cos(angle)).toFloat(),
                            h * 0.45f + (distance * kotlin.math.sin(angle)).toFloat()
                        )
                    )
                }
            }
        }
        Image(
            painter = painterResource(R.drawable.livi_hero),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    val arc = kotlin.math.sin(jump.value * Math.PI.toFloat())
                    translationY = bob * this.size.height * 0.02f - arc * this.size.height * 0.14f
                    val squash = 1f + 0.07f * arc
                    scaleX = squash
                    scaleY = squash
                    rotationZ = kotlin.math.sin(jump.value * 4f * Math.PI.toFloat()) * 6f * (1f - jump.value)
                }
        )
    }
}

private const val BURST_PARTICLES = 12

@Preview(showBackground = true)
@Composable
private fun AssistantAvatarPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AssistantAvatar(size = 96.dp)
        }
    }
}
