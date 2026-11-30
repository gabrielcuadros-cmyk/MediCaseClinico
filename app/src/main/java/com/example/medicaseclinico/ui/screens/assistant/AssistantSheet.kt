package com.example.medicaseclinico.ui.screens.assistant

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import kotlinx.coroutines.launch

/**
 * El asistente como hoja que sube desde abajo, sobre la pantalla en la que esté la
 * persona. Así el chat no es una "pantalla más" del grafo de navegación y no pierde
 * la conversación al cerrarse.
 *
 * @param onDismiss se llama cuando la hoja terminó de cerrarse (por arrastre, por el
 *   botón de cerrar o por "Atrás").
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        AssistantRoute(
            // Se anima el cierre y después se avisa: cerrar de golpe saltaría la animación.
            onClose = {
                scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
            },
            modifier = Modifier.fillMaxHeight()
        )
    }
}
