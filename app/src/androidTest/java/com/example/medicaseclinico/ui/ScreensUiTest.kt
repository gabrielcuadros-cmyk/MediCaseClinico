package com.example.medicaseclinico.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.medicaseclinico.domain.model.AssistantError
import com.example.medicaseclinico.domain.reminder.InsulinReminder
import com.example.medicaseclinico.ui.screens.assistant.AssistantScreen
import com.example.medicaseclinico.ui.screens.assistant.AssistantUiState
import com.example.medicaseclinico.ui.screens.auth.login.LoginScreen
import com.example.medicaseclinico.ui.screens.auth.login.LoginUiState
import com.example.medicaseclinico.ui.screens.reminders.RemindersScreen
import com.example.medicaseclinico.ui.screens.reminders.RemindersUiState
import com.example.medicaseclinico.ui.theme.MediCaseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de interfaz de las pantallas principales. Usan las pantallas sin estado (reciben el
 * estado y lambdas), así se comprueba lo que la persona ve y toca sin depender de Firebase ni del
 * estuche. Los textos se buscan por su contenido en español, los mismos de `strings.xml`.
 */
@RunWith(AndroidJUnit4::class)
class ScreensUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun login_muestra_el_formulario_y_avisa_al_pulsar_los_botones() {
        var signIn = 0
        var createAccount = 0
        composeRule.setContent {
            MediCaseTheme {
                LoginScreen(
                    uiState = LoginUiState(),
                    email = "",
                    password = "",
                    onEmailChange = {},
                    onPasswordChange = {},
                    onSignIn = { signIn++ },
                    onForgotPassword = {},
                    onCreateAccount = { createAccount++ }
                )
            }
        }

        composeRule.onNodeWithText("Correo electrónico").assertIsDisplayed()
        composeRule.onNodeWithText("Contraseña").assertIsDisplayed()
        composeRule.onNodeWithText("Iniciar Sesión").assertIsEnabled().performClick()
        composeRule.onNodeWithText("Crear cuenta").performClick()

        assertEquals(1, signIn)
        assertEquals(1, createAccount)
    }

    @Test
    fun recordatorios_vacio_ofrece_agregar_y_lista_muestra_las_horas() {
        composeRule.setContent {
            MediCaseTheme {
                RemindersScreen(
                    uiState = RemindersUiState.Empty,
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

        composeRule.onNodeWithText("Aún no tienes recordatorios").assertIsDisplayed()
        composeRule.onNodeWithText("Agregar recordatorio").assertIsDisplayed()
    }

    @Test
    fun recordatorios_con_datos_muestra_la_hora_en_24_horas() {
        composeRule.setContent {
            MediCaseTheme {
                RemindersScreen(
                    uiState = RemindersUiState.Success(
                        reminders = listOf(InsulinReminder.at(8, 30), InsulinReminder.at(20, 0, enabled = false)),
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

        composeRule.onNodeWithText("08:30").assertIsDisplayed()
        composeRule.onNodeWithText("20:00").assertIsDisplayed()
    }

    @Test
    fun chat_vacio_envia_la_pregunta_escrita() {
        var sent: String? = null
        composeRule.setContent {
            MediCaseTheme {
                AssistantScreen(
                    uiState = AssistantUiState.Empty,
                    calendarConnected = true,
                    onConnectCalendar = {},
                    onClose = {},
                    onSend = { sent = it },
                    onRetryLastQuestion = {},
                    onRetry = {},
                    onNewConversation = {}
                )
            }
        }

        composeRule.onNodeWithText("Pregúntame sobre tu estuche…").performTextInput("¿Cómo está mi insulina?")
        composeRule.onNodeWithContentDescription("Enviar pregunta").performClick()

        assertEquals("¿Cómo está mi insulina?", sent)
    }

    @Test
    fun chat_con_error_ofrece_reintentar() {
        var retried = 0
        composeRule.setContent {
            MediCaseTheme {
                AssistantScreen(
                    uiState = AssistantUiState.Error(AssistantError.NETWORK),
                    calendarConnected = true,
                    onConnectCalendar = {},
                    onClose = {},
                    onSend = {},
                    onRetryLastQuestion = {},
                    onRetry = { retried++ },
                    onNewConversation = {}
                )
            }
        }

        composeRule.onNodeWithText("Reintentar").performClick()

        assertEquals(1, retried)
    }
}
