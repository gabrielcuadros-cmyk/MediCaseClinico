package com.example.medicaseclinico.ui.screens.history.components

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medicaseclinico.R
import com.example.medicaseclinico.domain.model.InsulinSafety
import com.example.medicaseclinico.domain.model.TemperatureSummary
import com.example.medicaseclinico.ui.theme.FuturisticCardShape
import com.example.medicaseclinico.ui.theme.MediCaseTheme
import java.util.concurrent.TimeUnit

/**
 * Resumen del periodo: tiempo dentro del rango, tiempo fuera, pico más alto y alertas, más la
 * estimación orientativa de si la insulina pudo verse afectada.
 *
 * La estimación se dice siempre con texto e ícono (nunca solo con color) y lleva el aviso de que
 * no sustituye la opinión de un profesional de la salud.
 */
@Composable
fun TemperatureSummaryCard(
    summary: TemperatureSummary,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = FuturisticCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.history_summary_title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric(
                    label = stringResource(R.string.history_summary_in_range),
                    value = stringResource(R.string.history_summary_percent, summary.inRangePercent),
                    modifier = Modifier.weight(1f)
                )
                Metric(
                    label = stringResource(R.string.history_summary_out_of_range),
                    value = durationText(summary.outOfRangeMs),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Metric(
                    label = stringResource(R.string.history_summary_peak),
                    value = stringResource(R.string.temperature_value, summary.maxCelsius),
                    modifier = Modifier.weight(1f)
                )
                Metric(
                    label = stringResource(R.string.history_summary_alerts),
                    value = summary.alertCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
            SafetyBanner(safety = summary.safety)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Duración en horas y minutos; sin tiempo fuera de rango dice "Ninguno" en vez de "0 min". */
@Composable
private fun durationText(ms: Long): String {
    val hours = TimeUnit.MILLISECONDS.toHours(ms)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    return when {
        ms < TimeUnit.MINUTES.toMillis(1) -> stringResource(R.string.history_summary_none)
        hours == 0L -> stringResource(R.string.history_summary_minutes, minutes)
        else -> stringResource(R.string.history_summary_hours_minutes, hours, minutes)
    }
}

@Composable
private fun SafetyBanner(safety: InsulinSafety) {
    val status = MediCaseTheme.statusColors
    val (container, content, icon) = when (safety) {
        InsulinSafety.GOOD -> Triple(status.safeContainer, status.safe, Icons.Outlined.CheckCircle)
        InsulinSafety.REVIEW -> Triple(status.warningContainer, status.warning, Icons.Outlined.Info)
        InsulinSafety.AT_RISK -> Triple(status.criticalContainer, status.critical, Icons.Outlined.ErrorOutline)
    }
    Surface(shape = RoundedCornerShape(12.dp), color = container) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.Top
        ) {
            SafetyIcon(icon = icon, tint = content)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = stringResource(safety.titleRes()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = content
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(safety.messageRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.history_summary_disclaimer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SafetyIcon(icon: ImageVector, tint: Color) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
}

@StringRes
private fun InsulinSafety.titleRes(): Int = when (this) {
    InsulinSafety.GOOD -> R.string.history_safety_good_title
    InsulinSafety.REVIEW -> R.string.history_safety_review_title
    InsulinSafety.AT_RISK -> R.string.history_safety_risk_title
}

@StringRes
private fun InsulinSafety.messageRes(): Int = when (this) {
    InsulinSafety.GOOD -> R.string.history_safety_good_message
    InsulinSafety.REVIEW -> R.string.history_safety_review_message
    InsulinSafety.AT_RISK -> R.string.history_safety_risk_message
}

@Preview(showBackground = true, name = "Resumen · riesgo")
@Composable
private fun TemperatureSummaryCardPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            TemperatureSummaryCard(
                summary = TemperatureSummary(
                    inRangePercent = 82f,
                    outOfRangeMs = TimeUnit.MINUTES.toMillis(95),
                    maxCelsius = 33f,
                    minCelsius = 21f,
                    alertCount = 2,
                    safety = InsulinSafety.AT_RISK
                ),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
