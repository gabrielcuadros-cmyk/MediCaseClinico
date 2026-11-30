package com.example.medicaseclinico.ui.screens.dashboard.components

import com.example.medicaseclinico.ui.theme.FuturisticCardShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.medicaseclinico.R
import com.example.medicaseclinico.ui.components.GlowIcon
import com.example.medicaseclinico.ui.components.cascadeEntrance
import com.example.medicaseclinico.domain.model.RelativeTime
import com.example.medicaseclinico.ui.components.relativeTimeLabel
import com.example.medicaseclinico.ui.screens.dashboard.DashboardSection
import com.example.medicaseclinico.ui.screens.dashboard.PinLockStatus
import com.example.medicaseclinico.ui.screens.dashboard.QuickSectionsState
import com.example.medicaseclinico.ui.theme.MediCaseTheme

private val CardSpacing = 12.dp

/**
 * "Secciones rápidas" del Dashboard: atajos a las demás pestañas, cada uno con
 * un dato real de lo que hay dentro.
 *
 * @param visibleSections atajos que la cuenta puede usar: un invitado sin
 * permiso de temperatura o de ubicación no ve el atajo correspondiente. Se
 * reparten de dos en dos.
 */
@Composable
fun QuickSections(
    state: QuickSectionsState,
    onSectionClick: (DashboardSection) -> Unit,
    modifier: Modifier = Modifier,
    visibleSections: Set<DashboardSection> = DashboardSection.entries.toSet()
) {
    val cards = DashboardSection.entries.filter { it in visibleSections }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(CardSpacing)) {
        Text(
            text = stringResource(R.string.quick_sections_header),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp)
        )
        cards.chunked(2).forEach { row ->
            QuickRow {
                row.forEach { section ->
                    SectionCard(
                        section = section,
                        state = state,
                        onClick = { onSectionClick(section) },
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                // Una sola tarjeta en la fila conserva el ancho de media fila.
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun SectionCard(
    section: DashboardSection,
    state: QuickSectionsState,
    onClick: () -> Unit,
    modifier: Modifier
) {
    when (section) {
        DashboardSection.HISTORY -> QuickCard(
            title = stringResource(R.string.quick_history_title),
            description = stringResource(R.string.quick_history_description),
            status = stringResource(R.string.history_range_24h),
            icon = Icons.Outlined.Thermostat,
            onClick = onClick,
            modifier = modifier
        )
        DashboardSection.LOCATION -> QuickCard(
            title = stringResource(R.string.quick_location_title),
            description = stringResource(R.string.quick_location_description),
            // Sin ninguna posición del estuche no se inventa una hora.
            status = state.lastLocationElapsed?.let { relativeTimeLabel(it) }
                ?: stringResource(R.string.map_empty_no_signal_title),
            icon = Icons.Outlined.LocationOn,
            onClick = onClick,
            modifier = modifier
        )
        DashboardSection.ALERTS -> QuickCard(
            title = stringResource(R.string.quick_alerts_title),
            description = stringResource(R.string.quick_alerts_description),
            status = if (state.unreadAlerts > 0) {
                pluralStringResource(
                    R.plurals.quick_alerts_unread,
                    state.unreadAlerts,
                    state.unreadAlerts
                )
            } else {
                stringResource(R.string.quick_alerts_none)
            },
            icon = Icons.Outlined.ErrorOutline,
            onClick = onClick,
            modifier = modifier
        )
        DashboardSection.SETTINGS -> QuickCard(
            title = stringResource(R.string.quick_settings_title),
            description = stringResource(R.string.quick_settings_description),
            status = stringResource(
                when (state.pinLock) {
                    PinLockStatus.ENABLED -> R.string.quick_settings_pin_enabled
                    PinLockStatus.DISABLED -> R.string.quick_settings_pin_disabled
                    PinLockStatus.UNKNOWN -> R.string.value_unknown
                }
            ),
            icon = Icons.Outlined.Settings,
            onClick = onClick,
            modifier = modifier
        )
    }
}

/** Dos tarjetas lado a lado, a la misma altura aunque sus textos ocupen distinto. */
@Composable
private fun QuickRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(CardSpacing),
        content = content
    )
}

@Composable
private fun QuickCard(
    title: String,
    description: String,
    status: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Al tocarla se achica un poco y vuelve con rebote.
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "quickCardPress"
    )
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        // Un solo botón para los lectores de pantalla, con sus tres textos.
        modifier = modifier
            .cascadeEntrance()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .semantics(mergeDescendants = true) { role = Role.Button },
        shape = FuturisticCardShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                GlowIcon(icon = icon, size = 34.dp)
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Preview(showBackground = true, name = "Secciones rápidas")
@Composable
private fun QuickSectionsPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            QuickSections(
                state = QuickSectionsState(
                    lastLocationElapsed = RelativeTime.Minutes(2),
                    unreadAlerts = 0,
                    pinLock = PinLockStatus.ENABLED
                ),
                onSectionClick = {},
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}
