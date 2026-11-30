package com.example.medicaseclinico.ui.screens.assistant

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import android.speech.RecognizerIntent
import android.content.Intent
import android.content.ActivityNotFoundException
import android.app.Activity
import com.example.medicaseclinico.ui.theme.FuturisticCardShape
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medicaseclinico.R
import com.example.medicaseclinico.data.preferences.LanguageStore
import com.example.medicaseclinico.domain.model.AssistantError
import com.example.medicaseclinico.domain.model.ChatMessage
import com.example.medicaseclinico.domain.model.ChatRole
import com.example.medicaseclinico.ui.components.MediCaseLoadingState
import com.example.medicaseclinico.ui.components.MediCaseMessageState
import com.example.medicaseclinico.ui.components.defaultLoadingMessage
import com.example.medicaseclinico.ui.components.findActivity
import com.example.medicaseclinico.ui.components.openAppSettings
import com.example.medicaseclinico.ui.screens.assistant.components.AssistantAvatar
import com.example.medicaseclinico.ui.screens.assistant.components.LiviHero
import com.example.medicaseclinico.ui.screens.assistant.components.LiviMood
import com.example.medicaseclinico.ui.theme.MediCaseTheme
import kotlinx.coroutines.delay

private val ScreenPadding = 16.dp
private val BubbleMaxWidth = 300.dp
private val CardShape = FuturisticCardShape
private const val TYPING_DOT_COUNT = 3

/**
 * Entrada del asistente: conecta el ViewModel con la pantalla sin estado.
 *
 * El ViewModel es el de la actividad (no el de una ruta), por eso la
 * conversación sobrevive a cerrar y volver a abrir el asistente.
 */
@Composable
fun AssistantRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AssistantViewModel = viewModel(factory = AssistantViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val calendarConnected by viewModel.calendarConnected.collectAsStateWithLifecycle()
    val speakReplies by viewModel.speakReplies.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Voz: el motor se crea al abrir el chat y se libera al cerrarlo.
    val speech = remember { SpeechController(context) }
    DisposableEffect(speech) { onDispose { speech.shutdown() } }
    // Lo que ya estaba en la conversación al abrir no se vuelve a leer: solo las respuestas nuevas.
    val lastReply = (uiState as? AssistantUiState.Success)
        ?.messages?.lastOrNull()?.takeIf { it.role == ChatRole.ASSISTANT }
    var lastSpokenId by remember { mutableStateOf(lastReply?.id) }
    LaunchedEffect(lastReply?.id, speakReplies, speech.isReady) {
        if (lastReply != null && lastReply.id != lastSpokenId) {
            val speak = shouldSpeakReply(lastReply.id, lastSpokenId, speakReplies, speech.isReady)
            lastSpokenId = lastReply.id
            if (speak) speech.speak(toSpokenText(lastReply.text))
        }
    }
    // Al apagar la lectura se calla en el acto.
    LaunchedEffect(speakReplies) { if (!speakReplies) speech.stop() }

    // Al volver de los ajustes del sistema se vuelve a mirar si el permiso sigue dado.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onCalendarPermissionChanged() }

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onCalendarPermissionChanged()
        // Si el sistema ya no deja preguntar, solo queda la ficha de ajustes de la app.
        val activity = context.findActivity()
        val canAskAgain = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.READ_CALENDAR)
        if (!granted && !canAskAgain) openAppSettings(context)
    }

    AssistantScreen(
        uiState = uiState,
        calendarConnected = calendarConnected,
        onConnectCalendar = { calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR) },
        onClose = onClose,
        speakReplies = speakReplies,
        canSpeak = speech.isReady,
        onToggleSpeak = viewModel::toggleSpeakReplies,
        onSend = { question ->
            // Una pregunta nueva corta la respuesta anterior que se esté leyendo.
            speech.stop()
            viewModel.send(question)
        },
        onRetryLastQuestion = viewModel::retryLastQuestion,
        onRetry = viewModel::retry,
        onNewConversation = viewModel::clearConversation,
        modifier = modifier
    )
}

/** Chat con el asistente: cabecera, mensajes y barra para escribir. */
@Composable
fun AssistantScreen(
    uiState: AssistantUiState,
    calendarConnected: Boolean,
    onConnectCalendar: () -> Unit,
    onClose: () -> Unit,
    onSend: (String) -> Unit,
    speakReplies: Boolean = false,
    canSpeak: Boolean = false,
    onToggleSpeak: () -> Unit = {},
    onRetryLastQuestion: () -> Unit,
    onRetry: () -> Unit,
    onNewConversation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isThinking = (uiState as? AssistantUiState.Success)?.isThinking == true
    // El aviso del calendario se puede descartar; vuelve en la próxima sesión.
    var calendarBannerDismissed by rememberSaveable { mutableStateOf(false) }
    // Cada vez que LIVI termina de responder pone cara de cariño unos segundos.
    val lastAnswerId = (uiState as? AssistantUiState.Success)
        ?.messages?.lastOrNull()?.takeIf { it.role == ChatRole.ASSISTANT }?.id
    var showLove by remember { mutableStateOf(false) }
    LaunchedEffect(lastAnswerId) {
        if (lastAnswerId != null) {
            showLove = true
            delay(LOVE_DURATION_MS)
            showLove = false
        }
    }
    Surface(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AssistantHeader(
                isThinking = isThinking,
                mood = if (showLove && !isThinking) LiviMood.LOVE else null,
                canStartOver = uiState is AssistantUiState.Success,
                speakReplies = speakReplies,
                canSpeak = canSpeak,
                onToggleSpeak = onToggleSpeak,
                onNewConversation = onNewConversation,
                onClose = onClose
            )
            val canOfferCalendar = uiState is AssistantUiState.Empty || uiState is AssistantUiState.Success
            if (!calendarConnected && !calendarBannerDismissed && canOfferCalendar) {
                CalendarBanner(
                    onConnect = onConnectCalendar,
                    onDismiss = { calendarBannerDismissed = true }
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                when (uiState) {
                    AssistantUiState.Loading -> MediCaseLoadingState(message = defaultLoadingMessage())
                    AssistantUiState.Empty -> EmptyContent(
                        calendarConnected = calendarConnected,
                        onSuggestionSelected = onSend
                    )
                    is AssistantUiState.Error -> MediCaseMessageState(
                        icon = Icons.Outlined.CloudOff,
                        title = stringResource(uiState.error.titleRes()),
                        message = stringResource(uiState.error.messageRes()),
                        accentColor = MediCaseTheme.statusColors.critical,
                        accentContainerColor = MediCaseTheme.statusColors.criticalContainer,
                        actionLabel = stringResource(R.string.assistant_retry),
                        onAction = onRetry
                    )
                    is AssistantUiState.Success -> ConversationContent(
                        state = uiState,
                        onRetryLastQuestion = onRetryLastQuestion
                    )
                }
            }
            if (uiState !is AssistantUiState.Error && uiState !is AssistantUiState.Loading) {
                InputBar(enabled = !isThinking, onSend = onSend)
            }
        }
    }
}

@Composable
private fun AssistantHeader(
    isThinking: Boolean,
    mood: LiviMood?,
    canStartOver: Boolean,
    speakReplies: Boolean,
    canSpeak: Boolean,
    onToggleSpeak: () -> Unit,
    onNewConversation: () -> Unit,
    onClose: () -> Unit
) {
    val speakOn = stringResource(R.string.assistant_speak_on)
    val speakOff = stringResource(R.string.assistant_speak_off)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = ScreenPadding, end = 4.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssistantAvatar(size = 48.dp, isThinking = isThinking, mood = mood)
        Column(modifier = Modifier
            .weight(1f)
            .padding(start = 12.dp)) {
            Text(
                text = stringResource(R.string.assistant_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = stringResource(R.string.assistant_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        // Solo si el teléfono tiene voz en español; el estado se anuncia como interruptor.
        if (canSpeak) {
            IconButton(
                onClick = onToggleSpeak,
                modifier = Modifier.semantics {
                    role = Role.Switch
                    stateDescription = if (speakReplies) speakOn else speakOff
                }
            ) {
                Icon(
                    imageVector = if (speakReplies) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = stringResource(R.string.assistant_speak_toggle),
                    tint = if (speakReplies) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (canStartOver) {
            IconButton(onClick = onNewConversation) {
                Icon(
                    imageVector = Icons.Outlined.AddComment,
                    contentDescription = stringResource(R.string.assistant_new_conversation),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(R.string.assistant_close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Conversación vacía: saludo y preguntas para empezar con un toque. */
@Composable
private fun EmptyContent(
    calendarConnected: Boolean,
    onSuggestionSelected: (String) -> Unit
) {
    val suggestions = listOfNotNull(
        stringResource(R.string.assistant_suggestion_status),
        stringResource(R.string.assistant_suggestion_location),
        stringResource(R.string.assistant_suggestion_alerts),
        stringResource(R.string.assistant_suggestion_travel),
        stringResource(R.string.assistant_suggestion_weather),
        // Esta pregunta solo tiene sentido si el asistente puede leer la agenda.
        if (calendarConnected) stringResource(R.string.assistant_suggestion_agenda) else null
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ScreenPadding, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LiviHero(size = 230.dp)
        Spacer(modifier = Modifier.height(4.dp))
        GreetingBubble(text = stringResource(R.string.assistant_empty_greeting))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.assistant_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.assistant_suggestions_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        suggestions.forEachIndexed { index, suggestion ->
            AppearAnimation(delayMillis = 80 * index) {
                Surface(
                    onClick = { onSuggestionSelected(suggestion) },
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Text(
                        text = suggestion,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                    )
                }
            }
        }
    }
}

/**
 * El saludo de LIVI en una burbuja que se va escribiendo letra a letra. Los lectores de pantalla
 * reciben el texto completo desde el principio, sin esperar a la animación.
 */
@Composable
private fun GreetingBubble(text: String) {
    var visible by remember(text) { mutableIntStateOf(0) }
    LaunchedEffect(text) {
        visible = 0
        delay(350)
        while (visible < text.length) {
            delay(TYPEWRITER_DELAY_MS)
            visible++
        }
    }
    val shape = RoundedCornerShape(22.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = text }
    ) {
        Text(
            text = text.take(visible) + if (visible < text.length) "▌" else "",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp)
        )
    }
}

private const val TYPEWRITER_DELAY_MS = 42L
private const val LOVE_DURATION_MS = 3_000L

/** Invita a conectar el calendario, con lo que se lee dicho de frente, y se puede descartar. */
@Composable
private fun CalendarBanner(
    onConnect: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding, vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(R.string.assistant_calendar_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = stringResource(R.string.assistant_calendar_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onConnect) {
                    Text(
                        text = stringResource(R.string.assistant_calendar_connect),
                        fontWeight = FontWeight.SemiBold
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.assistant_calendar_dismiss))
                }
            }
        }
    }
}

@Composable
private fun ConversationContent(
    state: AssistantUiState.Success,
    onRetryLastQuestion: () -> Unit
) {
    val listState = rememberLazyListState()
    val itemCount = state.messages.size +
        (if (state.isThinking) 1 else 0) + (if (state.failure != null) 1 else 0)
    // Cada mensaje nuevo, el indicador o el aviso se muestran al final de la lista.
    LaunchedEffect(itemCount) {
        if (itemCount > 0) listState.animateScrollToItem(itemCount - 1)
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            horizontal = ScreenPadding,
            vertical = 8.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items = state.messages, key = { it.id }) { message ->
            AppearAnimation { MessageBubble(message = message) }
        }
        if (state.isThinking) {
            item(key = "typing") { TypingIndicator() }
        }
        state.failure?.let { failure ->
            item(key = "failure") {
                FailureBanner(error = failure, onRetry = onRetryLastQuestion)
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val isUser = message.role == ChatRole.USER
    val shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isUser) 18.dp else 4.dp,
        bottomEnd = if (isUser) 4.dp else 18.dp
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isUser) {
            AssistantAvatar(size = 36.dp, mood = LiviMood.HAPPY)
            Spacer(modifier = Modifier.size(4.dp))
        }
        Surface(
            shape = shape,
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            contentColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.widthIn(max = BubbleMaxWidth)
        ) {
            Text(
                text = if (isUser) buildAnnotatedString { append(message.text) } else assistantText(message.text),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }
    }
}

/** Respuesta del asistente con su negrita y viñetas ya interpretadas. */
private fun assistantText(raw: String) = buildAnnotatedString {
    parseChatText(raw).forEach { segment ->
        if (segment.bold) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(segment.text) }
        } else {
            append(segment.text)
        }
    }
}

/** Tres puntos que laten mientras el asistente prepara la respuesta. */
@Composable
private fun TypingIndicator() {
    val description = stringResource(R.string.assistant_typing)
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        AssistantAvatar(size = 36.dp, mood = LiviMood.THINKING, isThinking = true)
        Spacer(modifier = Modifier.size(4.dp))
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.semantics {
                contentDescription = description
                liveRegion = LiveRegionMode.Polite
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(TYPING_DOT_COUNT) { index ->
                    val phase by transition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 500, delayMillis = index * 150),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "dot$index"
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .graphicsLayer {
                                scaleX = phase
                                scaleY = phase
                            }
                            .alpha(phase)
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                    )
                }
            }
        }
    }
}

/** Aviso cuando la IA no pudo contestar, con "Reintentar" sobre la misma pregunta. */
@Composable
private fun FailureBanner(error: AssistantError, onRetry: () -> Unit) {
    val status = MediCaseTheme.statusColors
    Surface(
        shape = CardShape,
        color = status.warningContainer,
        border = BorderStroke(1.dp, status.warning),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = stringResource(error.failureRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            TextButton(onClick = onRetry) {
                Text(
                    text = stringResource(R.string.assistant_retry),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** Barra para escribir: campo, botón de enviar y el aviso de que la IA puede equivocarse. */
@Composable
private fun InputBar(enabled: Boolean, onSend: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val canSend = enabled && text.isNotBlank()
    // Dictado con el reconocimiento de voz del sistema: no pide permiso de micrófono ni gasta
    // tokens (solo el texto final llega a Gemini). El resultado se deja en el campo para revisarlo.
    val context = LocalContext.current
    val voiceIntent = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, LanguageStore.effectiveTag(context))
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }
    val voiceAvailable = remember { voiceIntent.resolveActivity(context.packageManager) != null }
    val voicePrompt = stringResource(R.string.assistant_voice_prompt)
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && !spoken.isNullOrBlank()) {
            text = (if (text.isBlank()) spoken else text + " " + spoken).take(AssistantViewModel.MAX_QUESTION_LENGTH)
        }
    }
    val send = {
        if (canSend) {
            onSend(text)
            text = ""
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // La hoja no reserva espacio para la barra de gestos: se deja aquí.
            .navigationBarsPadding()
            .padding(horizontal = ScreenPadding)
            .padding(top = 8.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(AssistantViewModel.MAX_QUESTION_LENGTH) },
                modifier = Modifier.weight(1f),
                placeholder = { Text(text = stringResource(R.string.assistant_input_hint)) },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() })
            )
            if (voiceAvailable) {
                IconButton(
                    enabled = enabled,
                    onClick = {
                        try {
                            voiceLauncher.launch(Intent(voiceIntent).putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt))
                        } catch (e: ActivityNotFoundException) {
                            // El servicio de voz desapareció entre la comprobación y el toque: no pasa nada.
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mic,
                        contentDescription = stringResource(R.string.assistant_voice_input),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.size(4.dp))
            Surface(
                onClick = { send() },
                enabled = canSend,
                shape = CircleShape,
                color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.assistant_send),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.assistant_disclaimer),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp)
        )
    }
}

/** Entrada suave: el contenido aparece subiendo un poco, una sola vez. */
@Composable
private fun AppearAnimation(delayMillis: Int = 0, content: @Composable () -> Unit) {
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visibleState,
        enter = fadeIn(tween(durationMillis = 280, delayMillis = delayMillis)) +
            slideInVertically(tween(durationMillis = 280, delayMillis = delayMillis)) { it / 4 }
    ) { content() }
}

@StringRes
private fun AssistantError.titleRes(): Int = when (this) {
    AssistantError.NOT_CONFIGURED -> R.string.assistant_error_not_configured_title
    else -> R.string.assistant_error_unknown_title
}

@StringRes
private fun AssistantError.messageRes(): Int = when (this) {
    AssistantError.NOT_CONFIGURED -> R.string.assistant_error_not_configured_message
    else -> R.string.assistant_error_unknown_message
}

@StringRes
private fun AssistantError.failureRes(): Int = when (this) {
    AssistantError.NETWORK -> R.string.assistant_failure_network
    AssistantError.QUOTA -> R.string.assistant_failure_quota
    AssistantError.SERVICE -> R.string.assistant_failure_service
    AssistantError.NO_ANSWER -> R.string.assistant_failure_no_answer
    AssistantError.NOT_CONFIGURED, AssistantError.UNKNOWN -> R.string.assistant_failure_unknown
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun AssistantScreenEmptyPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            AssistantScreen(
                uiState = AssistantUiState.Empty,
                calendarConnected = false,
                onConnectCalendar = {},
                onClose = {},
                onSend = {},
                onRetryLastQuestion = {},
                onRetry = {},
                onNewConversation = {}
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 640)
@Composable
private fun AssistantScreenConversationPreview() {
    MediCaseTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            AssistantScreen(
                uiState = AssistantUiState.Success(
                    messages = listOf(
                        ChatMessage(id = 0, role = ChatRole.USER, text = "¿Cómo está mi insulina?", timestamp = 0),
                        ChatMessage(
                            id = 1,
                            role = ChatRole.ASSISTANT,
                            text = "**Todo bien.** Tu insulina está dentro del rango seguro.",
                            timestamp = 0
                        )
                    ),
                    isThinking = true,
                    failure = null
                ),
                calendarConnected = true,
                onConnectCalendar = {},
                onClose = {},
                onSend = {},
                onRetryLastQuestion = {},
                onRetry = {},
                onNewConversation = {}
            )
        }
    }
}
