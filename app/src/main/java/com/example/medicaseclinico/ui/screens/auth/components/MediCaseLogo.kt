package com.example.medicaseclinico.ui.screens.auth.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.medicaseclinico.R
import com.example.medicaseclinico.ui.theme.MediCaseTheme

/**
 * Logotipo de MediCase: el maletín con la gota y su órbita, **sin fondo**, y el nombre escrito
 * por la app. Así se lee igual de bien sobre el tema claro y el oscuro (el nombre toma el color
 * del texto del tema y "Case" el de la marca) y no hace falta una tarjeta blanca detrás.
 *
 * Entra con un rebote, flota con suavidad y tiene un resplandor carmesí detrás.
 *
 * @param logoWidth ancho del emblema; el alto sale de su proporción.
 */
@Composable
fun MediCaseLogo(
    modifier: Modifier = Modifier,
    logoWidth: Dp = 220.dp
) {
    val transition = rememberInfiniteTransition(label = "logo")
    val float by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "logoFloat"
    )
    // Entrada: nace pequeño y transparente y se asienta con un resorte.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    val description = stringResource(R.string.auth_logo_description)

    Box(modifier = modifier.semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer {
                val scale = 0.6f + 0.4f * entrance.value
                scaleX = scale
                scaleY = scale
                alpha = entrance.value.coerceIn(0f, 1f)
                translationY = float * 5.dp.toPx()
            }
        ) {
            Image(
                painter = painterResource(R.drawable.logo_emblema),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.width(logoWidth)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.Center) {
                Text(
                    text = stringResource(R.string.logo_wordmark_medi),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.logo_wordmark_case),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Logotipo")
@Composable
private fun MediCaseLogoPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            MediCaseLogo(modifier = Modifier.padding(24.dp))
        }
    }
}
