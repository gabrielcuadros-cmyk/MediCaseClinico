package com.example.medicaseclinico.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SpaceDashboard
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.medicaseclinico.ui.theme.MediCaseTheme

/**
 * Barra de navegación inferior de MediCase Clínico con los 5 destinos fijos:
 * Inicio · Temp · Mapa · Alertas · Seguridad.
 *
 * Componente sin estado (stateless): no conoce al NavController.
 * Recibe qué pestaña está activa y avisa con [onNavigate] cuál se tocó.
 * Así se puede previsualizar y testear de forma aislada.
 *
 * @param currentDestination pestaña activa (se pinta en carmesí).
 * @param onNavigate callback al tocar una pestaña.
 * @param activeAlertsCount alertas sin revisar; si es > 0 se muestra un indicador rojo.
 * @param destinations pestañas que puede ver la cuenta (un invitado sin permiso no ve Temp o Mapa).
 */
@Composable
fun MediCaseNavigationBar(
    currentDestination: TopLevelDestination?,
    onNavigate: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
    activeAlertsCount: Int = 0,
    destinations: List<TopLevelDestination> = TopLevelDestination.entries
) {
    // Línea superior fina que separa la barra del contenido, como en el diseño.
    Column(modifier = modifier) {
        HorizontalDivider(
            thickness = NAV_BAR_BORDER_THICKNESS,
            color = MaterialTheme.colorScheme.outline
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = NAV_BAR_ELEVATION
        ) {
            destinations.forEach { destination ->
                val isSelected = destination == currentDestination
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onNavigate(destination) },
                    icon = {
                        NavigationIcon(
                            destination = destination,
                            isSelected = isSelected,
                            activeAlertsCount = activeAlertsCount
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(destination.labelRes),
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        // Píldora luminosa que se desliza hacia la pestaña activa (la anima Material).
                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

/** Ícono de cada pestaña, con indicador rojo en "Alertas" si hay alertas activas. */
@Composable
private fun NavigationIcon(
    destination: TopLevelDestination,
    isSelected: Boolean,
    activeAlertsCount: Int
) {
    val icon = if (isSelected) destination.selectedIcon else destination.unselectedIcon
    // El ícono activo "salta" con un resorte al elegirse.
    val scale by animateFloatAsState(
        targetValue = if (isSelected) ACTIVE_ICON_SCALE else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "navIconScale"
    )
    val bounce = Modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
    if (destination == TopLevelDestination.ALERTS && activeAlertsCount > 0) {
        BadgedBox(
            modifier = bounce,
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) {
                    Text(text = formatBadgeCount(activeAlertsCount))
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null, modifier = bounce)
    }
}

private const val ACTIVE_ICON_SCALE = 1.18f

/** "99+" para no desbordar el indicador con cifras grandes. */
private fun formatBadgeCount(count: Int): String =
    if (count > MAX_BADGE_COUNT) "$MAX_BADGE_COUNT+" else count.toString()

// ------------------------------------------------------------------
//  Íconos por destino (relleno = activo, contorno = inactivo).
// ------------------------------------------------------------------
private val TopLevelDestination.selectedIcon: ImageVector
    get() = when (this) {
        TopLevelDestination.HOME -> Icons.Rounded.SpaceDashboard
        TopLevelDestination.TEMPERATURE -> Icons.Rounded.Thermostat
        TopLevelDestination.MAP -> Icons.Rounded.Explore
        TopLevelDestination.ALERTS -> Icons.Rounded.NotificationsActive
        TopLevelDestination.SECURITY -> Icons.Rounded.Shield
    }

private val TopLevelDestination.unselectedIcon: ImageVector
    get() = when (this) {
        TopLevelDestination.HOME -> Icons.Outlined.SpaceDashboard
        TopLevelDestination.TEMPERATURE -> Icons.Outlined.Thermostat
        TopLevelDestination.MAP -> Icons.Outlined.Explore
        TopLevelDestination.ALERTS -> Icons.Outlined.NotificationsNone
        TopLevelDestination.SECURITY -> Icons.Outlined.Shield
    }

// ------------------------------------------------------------------
//  Conexión con el NavController
// ------------------------------------------------------------------
/**
 * Observa la ruta actual del NavController y la traduce a un destino de primer nivel.
 */
@Composable
fun NavHostController.currentTopLevelDestination(): TopLevelDestination? {
    val backStackEntry by currentBackStackEntryAsState()
    return TopLevelDestination.fromRoute(backStackEntry?.destination?.route)
}

private val NAV_BAR_BORDER_THICKNESS = Dp(1f)
private val NAV_BAR_ELEVATION = Dp(0f)
private const val MAX_BADGE_COUNT = 99

// ------------------------------------------------------------------
//  Vista previa
// ------------------------------------------------------------------
@Preview(showBackground = true, name = "Barra inferior - Inicio activo")
@Composable
private fun MediCaseNavigationBarPreview() {
    MediCaseTheme {
        MediCaseNavigationBar(
            currentDestination = TopLevelDestination.HOME,
            onNavigate = {}
        )
    }
}