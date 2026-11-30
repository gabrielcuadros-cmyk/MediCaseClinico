package com.example.medicaseclinico.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/**
 * Forma de los bloques (tarjetas): esquinas grandes en una diagonal y pequeñas en la otra.
 * Rompe la monotonía del rectángulo redondeado y da el aire "tecnológico" de la marca, sin
 * perder espacio ni legibilidad. Una sola definición para que todas las pantallas coincidan.
 */
val FuturisticCardShape = RoundedCornerShape(topStart = 26.dp, topEnd = 8.dp, bottomEnd = 26.dp, bottomStart = 8.dp)

/** Para bloques pequeños (insignias, fichas): la misma idea en menor tamaño. */
val FuturisticChipShape = RoundedCornerShape(topStart = 14.dp, topEnd = 5.dp, bottomEnd = 14.dp, bottomStart = 5.dp)
