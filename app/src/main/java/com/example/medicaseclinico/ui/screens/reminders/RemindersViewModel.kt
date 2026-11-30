package com.example.medicaseclinico.ui.screens.reminders

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.medicaseclinico.MediCaseApplication
import com.example.medicaseclinico.domain.reminder.InsulinReminder
import com.example.medicaseclinico.domain.reminder.ReminderError
import com.example.medicaseclinico.domain.reminder.ReminderException
import com.example.medicaseclinico.domain.repository.ReminderRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Aviso pendiente de mostrar tras intentar cambiar la lista. */
enum class RemindersMessage { LIMIT_REACHED, ALREADY_EXISTS, SAVE_FAILED }

/** Estado de la pantalla de recordatorios de insulina. */
@Immutable
sealed interface RemindersUiState {
    data object Loading : RemindersUiState

    /** Aún no hay ningún recordatorio. */
    data object Empty : RemindersUiState

    data class Success(
        val reminders: List<InsulinReminder>,
        val canAddMore: Boolean,
        val message: RemindersMessage?
    ) : RemindersUiState

    data object Error : RemindersUiState
}

/**
 * Prepara la pantalla de recordatorios y aplica los cambios (añadir, apagar, quitar) a través del
 * repositorio, que también reprograma las alarmas del sistema.
 */
class RemindersViewModel(
    private val reminderRepository: ReminderRepository
) : ViewModel() {

    private val message = MutableStateFlow<RemindersMessage?>(null)
    private val retryTrigger = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<RemindersUiState> =
        retryTrigger
            .flatMapLatest { observe() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = RemindersUiState.Loading
            )

    private fun observe(): Flow<RemindersUiState> =
        combine(reminderRepository.reminders, message) { reminders, pending ->
            if (reminders.isEmpty()) {
                RemindersUiState.Empty
            } else {
                RemindersUiState.Success(
                    reminders = reminders,
                    canAddMore = reminders.size < InsulinReminder.MAX_REMINDERS,
                    message = pending
                )
            }
        }
            .onStart { emit(RemindersUiState.Loading) }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                emit(RemindersUiState.Error)
            }

    fun add(minuteOfDay: Int) = apply { reminderRepository.add(minuteOfDay) }

    fun remove(minuteOfDay: Int) = apply { reminderRepository.remove(minuteOfDay) }

    fun setEnabled(minuteOfDay: Int, enabled: Boolean) =
        apply { reminderRepository.setEnabled(minuteOfDay, enabled) }

    /** La pantalla ya mostró el aviso: no debe repetirse al girar el teléfono. */
    fun onMessageShown() {
        message.update { null }
    }

    fun retry() {
        retryTrigger.update { it + 1 }
    }

    private fun apply(action: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val failure = action().exceptionOrNull() ?: return@launch
            message.value = when ((failure as? ReminderException)?.error) {
                ReminderError.LIMIT_REACHED -> RemindersMessage.LIMIT_REACHED
                ReminderError.ALREADY_EXISTS -> RemindersMessage.ALREADY_EXISTS
                else -> RemindersMessage.SAVE_FAILED
            }
        }
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (checkNotNull(this[APPLICATION_KEY]) as MediCaseApplication).container
                RemindersViewModel(reminderRepository = container.reminderRepository)
            }
        }
    }
}
