package com.example.medicaseclinico.ui.screens.assistant.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.medicaseclinico.R
import com.example.medicaseclinico.ui.theme.MediCaseTheme
import kotlin.math.roundToInt

private val ButtonSize = 76.dp
private val AvatarSize = 76.dp
private val Margin = 16.dp
private const val TILT_PER_PIXEL = 1.6f
private const val MAX_TILT = 22f

/**
 * Avatar flotante del asistente, abajo a la derecha de la app.
 *
 * Aparece con un rebote, late suavemente, se achica al tocarlo y se puede
 * arrastrar a otro lugar de la pantalla (dentro de ella) por si tapa un botón.
 * Ocupa todo el espacio que se le da pero solo atiende toques sobre el avatar:
 * el resto de la pantalla sigue siendo de la pantalla de debajo.
 *
 * @param isThinking mientras el asistente prepara una respuesta, el avatar lo muestra.
 * @param hasAlert hay alertas sin ver: LIVI pone cara de aviso para invitar a abrir el chat.
 */
@Composable
fun AssistantFloatingButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isThinking: Boolean = false,
    hasAlert: Boolean = false
) {
    val appearState = remember { MutableTransitionState(false).apply { targetState = true } }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.9f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "press"
    )

    // Cuánto lo arrastró la persona desde su esquina; se conserva al girar el teléfono.
    var dragX by rememberSaveable { mutableFloatStateOf(0f) }
    var dragY by rememberSaveable { mutableFloatStateOf(0f) }
    val hint = stringResource(R.string.assistant_open_hint)
    // Al arrastrarlo LIVI se inclina hacia donde va y vuelve a enderezarse con un resorte.
    var tiltTarget by remember { mutableFloatStateOf(0f) }
    val tilt by animateFloatAsState(
        targetValue = tiltTarget,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "tilt"
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        // Recorrido máximo hacia la izquierda y hacia arriba sin salirse de la pantalla.
        val maxLeft = with(density) { (maxWidth - ButtonSize - Margin * 2).toPx() }.coerceAtLeast(0f)
        val maxUp = with(density) { (maxHeight - ButtonSize - Margin * 2).toPx() }.coerceAtLeast(0f)

        AnimatedVisibility(
            visibleState = appearState,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Margin),
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) +
                fadeIn()
        ) {
            Surface(
                onClick = onClick,
                interactionSource = interactionSource,
                shape = CircleShape,
                // Sin fondo propio: LIVI trae su resplandor y su aro luminoso.
                color = androidx.compose.ui.graphics.Color.Transparent,
                modifier = Modifier
                    .size(ButtonSize)
                    .offset { IntOffset(dragX.roundToInt(), dragY.roundToInt()) }
                    .graphicsLayer {
                        scaleX = pressScale
                        scaleY = pressScale
                    }
                    .pointerInput(maxLeft, maxUp) {
                        detectDragGestures(
                            onDragEnd = { tiltTarget = 0f },
                            onDragCancel = { tiltTarget = 0f }
                        ) { change, amount ->
                            change.consume()
                            tiltTarget = (amount.x * TILT_PER_PIXEL).coerceIn(-MAX_TILT, MAX_TILT)
                            dragX = (dragX + amount.x).coerceIn(-maxLeft, 0f)
                            dragY = (dragY + amount.y).coerceIn(-maxUp, 0f)
                        }
                    }
                    .semantics { stateDescription = hint }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AssistantAvatar(
                        modifier = Modifier.graphicsLayer { rotationZ = tilt },
                        size = AvatarSize,
                        isThinking = isThinking,
                        mood = if (hasAlert && !isThinking) LiviMood.ALERT else null,
                        contentDescription = stringResource(R.string.assistant_open)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun AssistantFloatingButtonPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            AssistantFloatingButton(onClick = {})
        }
    }
}
