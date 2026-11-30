package com.example.medicaseclinico.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medicaseclinico.R
import com.example.medicaseclinico.ui.screens.auth.components.MediCaseLogo
import com.example.medicaseclinico.ui.theme.MediCaseTheme

/**
 * Pantalla de bienvenida: el maletín animado sobre fondo liso, que se desvanece hacia el login.
 *
 * Mientras se comprueba la sesión hay que esperar de todos modos, así que en vez de una rueda de
 * carga se enseña la marca. Se muestra [visible] mientras haga falta y sale con un fundido.
 *
 * @param visible true mientras debe verse; al pasar a false se desvanece.
 */
@Composable
fun MediCaseSplash(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        exit = fadeOut(tween(450)) + scaleOut(targetScale = 1.06f, animationSpec = tween(450))
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            val tagline = remember { Animatable(0f) }
            LaunchedEffect(Unit) { tagline.animateTo(1f, tween(900, delayMillis = 500, easing = FastOutSlowInEasing)) }
            Box(modifier = Modifier.fillMaxSize()) {
                MediCaseLogo(modifier = Modifier.align(Alignment.Center), logoWidth = 240.dp)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 72.dp, start = 48.dp, end = 48.dp)
                        .graphicsLayer {
                            alpha = tagline.value
                            translationY = (1f - tagline.value) * 16.dp.toPx()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.splash_tagline),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    LinearProgressIndicator(modifier = Modifier.width(96.dp).fillMaxWidth())
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Bienvenida")
@Composable
private fun MediCaseSplashPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(modifier = Modifier.background(MaterialTheme.colorScheme.surface)) {
                MediCaseSplash(visible = true)
            }
        }
    }
}
