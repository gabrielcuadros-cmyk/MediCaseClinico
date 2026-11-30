package com.example.medicaseclinico.ui

import kotlinx.coroutines.delay
import com.example.medicaseclinico.ui.components.MediCaseSplash
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.medicaseclinico.R
import com.example.medicaseclinico.domain.assistant.canUseAssistant
import com.example.medicaseclinico.ui.components.FuturisticBackdrop
import com.example.medicaseclinico.ui.components.MediCaseLoadingState
import com.example.medicaseclinico.ui.components.MediCaseMessageState
import com.example.medicaseclinico.ui.navigation.AuthNavGraph
import com.example.medicaseclinico.ui.navigation.MediCaseNavGraph
import com.example.medicaseclinico.ui.navigation.MediCaseNavigationBar
import com.example.medicaseclinico.ui.navigation.TopLevelDestination
import com.example.medicaseclinico.ui.navigation.currentTopLevelDestination
import com.example.medicaseclinico.ui.navigation.navigateToTopLevel
import com.example.medicaseclinico.ui.navigation.swipeBetweenTabs
import com.example.medicaseclinico.ui.screens.assistant.AssistantSheet
import com.example.medicaseclinico.ui.screens.assistant.components.AssistantFloatingButton
import com.example.medicaseclinico.ui.theme.MediCaseTheme

/**
 * Raíz de MediCase Clínico: la compuerta de sesión.
 *
 * Sin sesión solo existen las pantallas de cuenta; con sesión, la app. Son
 * dos grafos de navegación separados para que, tras cerrar sesión, "Atrás" no
 * pueda devolver a una pantalla con los datos del estuche.
 *
 * @param launchDestination pestaña pedida desde fuera de la app (widget), o
 *   null. Sin sesión espera: se abre en cuanto el usuario entra.
 * @param onLaunchDestinationHandled avisa que ya se abrió, para no repetirlo.
 */
@Composable
fun MediCaseApp(
    modifier: Modifier = Modifier,
    launchDestination: TopLevelDestination? = null,
    onLaunchDestinationHandled: () -> Unit = {},
    viewModel: MediCaseAppViewModel = viewModel(factory = MediCaseAppViewModel.Factory)
) {
    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    // Bienvenida: dura un mínimo para que se aprecie y, si la sesión aún se comprueba, espera.
    // Se guarda para no repetirse al girar el teléfono.
    var splashMinimumDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(SPLASH_MINIMUM_MS)
        splashMinimumDone = true
    }

    // El degradado animado va detrás de todas las pantallas (todas son transparentes).
    Box(modifier = modifier.fillMaxSize()) {
        if (sessionState == SessionState.SIGNED_OUT) {
            // Inicio de sesión: fondo liso y sobrio, sin degradado ni cuadrícula.
            Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface))
        } else {
            FuturisticBackdrop()
        }
        when (sessionState) {
            SessionState.CHECKING ->
                AccountSurface(modifier = Modifier) {
                    MediCaseLoadingState(message = stringResource(R.string.session_checking))
                }

            SessionState.SIGNED_OUT ->
                AccountSurface(modifier = Modifier) { AuthNavGraph() }

            // El dueño quitó el acceso: no se muestra nada del estuche, solo salir.
            SessionState.REVOKED ->
                AccountSurface(modifier = Modifier) {
                    MediCaseMessageState(
                        icon = Icons.Outlined.Block,
                        title = stringResource(R.string.access_revoked_title),
                        message = stringResource(R.string.access_revoked_message),
                        accentColor = MediCaseTheme.statusColors.critical,
                        accentContainerColor = MediCaseTheme.statusColors.criticalContainer,
                        actionLabel = stringResource(R.string.access_revoked_sign_out),
                        onAction = viewModel::signOut
                    )
                }

            // El estuche es de otra cuenta: cada administrador ve solo el suyo.
            SessionState.NOT_LINKED ->
                AccountSurface(modifier = Modifier) {
                    MediCaseMessageState(
                        icon = Icons.Outlined.Block,
                        title = stringResource(R.string.case_not_linked_title),
                        message = stringResource(R.string.case_not_linked_message),
                        accentColor = MediCaseTheme.statusColors.warning,
                        accentContainerColor = MediCaseTheme.statusColors.warningContainer,
                        actionLabel = stringResource(R.string.access_revoked_sign_out),
                        onAction = viewModel::signOut
                    )
                }

            SessionState.SIGNED_IN ->
                MainApp(
                    viewModel = viewModel,
                    onSignOut = viewModel::signOut,
                    launchDestination = launchDestination,
                    onLaunchDestinationHandled = onLaunchDestinationHandled,
                    modifier = Modifier
                )

            // Sin servicio de cuentas no hay sesión que cerrar.
            SessionState.NOT_REQUIRED ->
                MainApp(
                    viewModel = viewModel,
                    onSignOut = null,
                    launchDestination = launchDestination,
                    onLaunchDestinationHandled = onLaunchDestinationHandled,
                    modifier = Modifier
                )
        }
        MediCaseSplash(visible = !splashMinimumDone || sessionState == SessionState.CHECKING)
    }
}

/** Tiempo mínimo que se ve la bienvenida: lo justo para apreciar el logo sin hacer esperar. */
private const val SPLASH_MINIMUM_MS = 1_800L

/**
 * Fondo de las pantallas sin barra inferior. La app dibuja de borde a borde,
 * así que aquí se dejan libres las barras del sistema y el teclado.
 */
@Composable
private fun AccountSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.safeDrawingPadding()) { content() }
    }
}

/** La app con sesión: barra inferior persistente + grafo de navegación. */
@Composable
private fun MainApp(
    viewModel: MediCaseAppViewModel,
    onSignOut: (() -> Unit)?,
    launchDestination: TopLevelDestination?,
    onLaunchDestinationHandled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()

    // Acceso directo del widget: se navega con la misma lógica que la barra inferior.
    LaunchedEffect(launchDestination) {
        if (launchDestination != null) {
            navController.navigateToTopLevel(launchDestination)
            onLaunchDestinationHandled()
        }
    }
    val unreadAlertsCount by viewModel.unreadAlertsCount.collectAsStateWithLifecycle()
    // La sesión solo llega aquí con el acceso resuelto; hasta entonces, la espera.
    val access = viewModel.caseAccess.collectAsStateWithLifecycle().value
    if (access == null) {
        AccountSurface(modifier = modifier) {
            MediCaseLoadingState(message = stringResource(R.string.session_checking))
        }
        return
    }

    var assistantOpen by rememberSaveable { mutableStateOf(false) }
    val canUseAssistant = access.canUseAssistant()

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            MediCaseNavigationBar(
                currentDestination = navController.currentTopLevelDestination(),
                onNavigate = { destination -> navController.navigateToTopLevel(destination) },
                activeAlertsCount = unreadAlertsCount,
                destinations = TopLevelDestination.visibleFor(access)
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        // Solo las pantallas que son una pestaña se pueden cambiar arrastrando hacia los lados.
        val route = navController.currentBackStackEntryAsState().value?.destination?.route
        // El Mapa queda fuera: ahí arrastrar es para mover el mapa, no para cambiar de pestaña.
        val swipeableTab = TopLevelDestination.entries.firstOrNull { it.route == route }
            ?.takeIf { it != TopLevelDestination.MAP }
        val visibleTabs = TopLevelDestination.visibleFor(access)
        Box(modifier = Modifier
            .padding(innerPadding)
            .fillMaxSize()
            .swipeBetweenTabs(
                current = swipeableTab,
                visible = visibleTabs,
                onNavigate = { navController.navigateToTopLevel(it) }
            )) {
            MediCaseNavGraph(
                navController = navController,
                access = access,
                onSignOut = onSignOut
            )
            // El avatar vive encima de todas las pestañas, justo sobre la barra inferior.
            if (canUseAssistant) {
                AssistantFloatingButton(
                    onClick = { assistantOpen = true },
                    hasAlert = unreadAlertsCount > 0
                )
            }
        }
    }

    if (assistantOpen && canUseAssistant) {
        AssistantSheet(onDismiss = { assistantOpen = false })
    }
}
