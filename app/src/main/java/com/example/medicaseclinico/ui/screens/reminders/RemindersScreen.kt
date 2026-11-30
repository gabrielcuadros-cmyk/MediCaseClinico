package com.example.medicaseclinico.ui.screens.reminders

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medicaseclinico.R
import com.example.medicaseclinico.domain.reminder.InsulinReminder
import com.example.medicaseclinico.ui.components.MediCaseBackButton
import com.example.medicaseclinico.ui.components.MediCaseLoadingState
import com.example.medicaseclinico.ui.components.MediCaseMessageState
import com.example.medicaseclinico.ui.theme.FuturisticCardShape
import com.example.medicaseclinico.ui.theme.MediCaseTheme
import java.util.Locale

private val ScreenPadding = 16.dp

/** Entrada de la pantalla: conecta el ViewModel y decide el formato de hora (12 o 24 h) del teléfono. */
@Composable
fun RemindersRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RemindersViewModel = viewModel(factory = RemindersViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    RemindersScreen(
        uiState = uiState,
        is24Hour = is24Hour,
        onBack = onBack,
        onAdd = viewModel::add,
        onRemove = viewModel::remove,
        onToggle = viewModel::setEnabled,
        onMessageShown = viewModel::onMessageShown,
        onRetry = viewModel::retry,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RemindersScreen(
    uiState: RemindersUiState,
    is24Hour: Boolean,
    onBack: () -> Unit,
    onAdd: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onToggle: (Int, Boolean) -> Unit,
    onMessageShown: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var picking by rememberSaveable { mutableStateOf(false) }

    // Los avisos se muestran con el texto que corresponde y se descartan para no repetirse.
    val limitText = stringResource(R.string.reminders_limit_reached, InsulinReminder.MAX_REMINDERS)
    val existsText = stringResource(R.string.reminders_already_exists)
    val failedText = stringResource(R.string.reminders_save_failed)
    val pendingMessage = (uiState as? RemindersUiState.Success)?.message
    LaunchedEffect(pendingMessage) {
        val text = when (pendingMessage) {
            RemindersMessage.LIMIT_REACHED -> limitText
            RemindersMessage.ALREADY_EXISTS -> existsText
            RemindersMessage.SAVE_FAILED -> failedText
            null -> null
        }
        if (text != null) {
            snackbarHostState.showSnackbar(text)
            onMessageShown()
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.reminders_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    MediCaseBackButton(onClick = onBack, modifier = Modifier.padding(start = 12.dp, end = 8.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Text(
                text = stringResource(R.string.reminders_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ScreenPadding)
            )
            Spacer(modifier = Modifier.height(12.dp))
            when (uiState) {
                RemindersUiState.Loading -> MediCaseLoadingState(message = stringResource(R.string.reminders_loading))

                RemindersUiState.Empty -> Column(modifier = Modifier.fillMaxSize()) {
                    MediCaseMessageState(
                        icon = Icons.Outlined.NotificationsNone,
                        title = stringResource(R.string.reminders_empty_title),
                        message = stringResource(R.string.reminders_empty_message),
                        accentColor = MaterialTheme.colorScheme.primary,
                        accentContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    AddButton(onClick = { picking = true }, modifier = Modifier.padding(ScreenPadding))
                }

                is RemindersUiState.Success -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = ScreenPadding, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.reminders, key = { it.minuteOfDay }) { reminder ->
                        ReminderRow(
                            reminder = reminder,
                            is24Hour = is24Hour,
                            onToggle = { onToggle(reminder.minuteOfDay, it) },
                            onRemove = { onRemove(reminder.minuteOfDay) }
                        )
                    }
                    item {
                        if (uiState.canAddMore) {
                            AddButton(onClick = { picking = true }, modifier = Modifier.padding(top = 6.dp))
                        }
                        Text(
                            text = stringResource(R.string.reminders_timing_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }

                RemindersUiState.Error -> MediCaseMessageState(
                    icon = Icons.Outlined.ErrorOutline,
                    title = stringResource(R.string.reminders_error_title),
                    message = stringResource(R.string.reminders_error_message),
                    accentColor = MaterialTheme.colorScheme.error,
                    accentContainerColor = MaterialTheme.colorScheme.errorContainer,
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = onRetry
                )
            }
        }
    }

    if (picking) {
        TimePickerDialog(
            is24Hour = is24Hour,
            onConfirm = { minuteOfDay ->
                picking = false
                onAdd(minuteOfDay)
            },
            onDismiss = { picking = false }
        )
    }
}

@Composable
private fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)
    ) {
        Icon(imageVector = Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = stringResource(R.string.reminders_add), fontWeight = FontWeight.SemiBold)
    }
}

/** Una hora con su interruptor (accesible como Switch en toda la fila) y su botón de borrar. */
@Composable
private fun ReminderRow(
    reminder: InsulinReminder,
    is24Hour: Boolean,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit
) {
    val time = formatTime(reminder, is24Hour)
    Surface(
        shape = FuturisticCardShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .toggleable(value = reminder.enabled, role = Role.Switch, onValueChange = onToggle),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccessTime,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = time,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.reminders_every_day),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // onCheckedChange = null: el toque lo gestiona la fila entera.
                Switch(checked = reminder.enabled, onCheckedChange = null)
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.reminders_delete, time),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    is24Hour: Boolean,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberTimePickerState(initialHour = DEFAULT_HOUR, initialMinute = 0, is24Hour = is24Hour)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.reminders_picker_title)) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(InsulinReminder.at(state.hour, state.minute).minuteOfDay) }) {
                Text(text = stringResource(R.string.reminders_picker_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = stringResource(R.string.action_cancel)) }
        }
    )
}

/** Hora inicial del selector: la mañana, la más habitual para la primera dosis. */
private const val DEFAULT_HOUR = 8

/** "08:30" en 24 h o "8:30 a. m." en 12 h, según el teléfono. */
private fun formatTime(reminder: InsulinReminder, is24Hour: Boolean): String =
    if (is24Hour) {
        String.format(Locale.getDefault(), "%02d:%02d", reminder.hour, reminder.minute)
    } else {
        val hour12 = (reminder.hour % 12).let { if (it == 0) 12 else it }
        val suffix = if (reminder.hour < 12) "a. m." else "p. m."
        String.format(Locale.getDefault(), "%d:%02d %s", hour12, reminder.minute, suffix)
    }

@Preview(showBackground = true, name = "Recordatorios")
@Composable
private fun RemindersScreenPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            RemindersScreen(
                uiState = RemindersUiState.Success(
                    reminders = listOf(InsulinReminder.at(8, 0), InsulinReminder.at(20, 30, enabled = false)),
                    canAddMore = true,
                    message = null
                ),
                is24Hour = true,
                onBack = {},
                onAdd = {},
                onRemove = {},
                onToggle = { _, _ -> },
                onMessageShown = {},
                onRetry = {}
            )
        }
    }
}
