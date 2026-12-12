package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.LiveDirectionSettings
import com.example.audio.LiveDirectorManager
import com.example.audio.LiveEnergyLevel
import com.example.audio.LivePauseStyle
import com.example.audio.TranscriptMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID

private const val TAG = "LiveDirectorVM"

enum class LiveConnectionState {
    IDLE,
    CONNECTING,
    LIVE
}

enum class LiveCuePad(
    val id: String,
    val label: String,
    val shortBadge: String,
    val promptDirective: String
) {
    FASTER(
        id = "faster",
        label = "Más Rápido",
        shortBadge = "+Ritmo",
        promptDirective = "[DIRECCIÓN EN VIVO] Acelera notablemente tu ritmo de narración ahora, habla más ágil y dinámico."
    ),
    SLOWER(
        id = "slower",
        label = "Más Lento",
        shortBadge = "-Ritmo",
        promptDirective = "[DIRECCIÓN EN VIVO] Reduce la velocidad de tu voz ahora, habla pausado, profundo y muy articulado."
    ),
    DRAMATIC_PAUSE(
        id = "pause",
        label = "Pausa Dramática",
        shortBadge = "2s",
        promptDirective = "[DIRECCIÓN EN VIVO] Haz una pausa dramática de suspenso antes de tu siguiente frase clave y enfatízala."
    ),
    MORE_EMOTION(
        id = "emotion",
        label = "Más Emoción",
        shortBadge = "+Fuerza",
        promptDirective = "[DIRECCIÓN EN VIVO] Eleva la emoción y expresividad vocal ahora, dale mucha fuerza e intención a las palabras."
    ),
    REPEAT_TAKE(
        id = "repeat",
        label = "Repetir Toma",
        shortBadge = "Toma 2",
        promptDirective = "[DIRECCIÓN EN VIVO] Repite la última frase de narración aplicando exactamente el ritmo, energía y pausas actuales."
    ),
    VIRAL_HOOK(
        id = "hook",
        label = "Gancho Viral",
        shortBadge = "5s Hook",
        promptDirective = "[DIRECCIÓN EN VIVO] Improvisa en voz alta un gancho viral de 5 segundos para abrir el video de YouTube con el ritmo actual."
    )
}

data class LiveDirectorUiState(
    val connectionState: LiveConnectionState = LiveConnectionState.IDLE,
    val selectedVoice: String = "Kore",
    val direction: LiveDirectionSettings = LiveDirectionSettings(),
    val rehearsalInput: String = "",
    val lastCueFeedback: String? = null,
    val activeCuePadId: String? = null,
    val transcripts: List<TranscriptMessage> = emptyList(),
    val errorMessage: String? = null
)

class LiveDirectorViewModel(
    private val liveManager: LiveDirectorManager = LiveDirectorManager()
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveDirectorUiState())
    val uiState: StateFlow<LiveDirectorUiState> = _uiState.asStateFlow()

    private var sessionJob: Job? = null
    private var paceSyncJob: Job? = null
    private var cueResetJob: Job? = null

    fun selectVoice(voiceName: String) {
        if (_uiState.value.connectionState == LiveConnectionState.IDLE) {
            _uiState.update { it.copy(selectedVoice = voiceName) }
        }
    }

    fun updateRehearsalInput(text: String) {
        _uiState.update { it.copy(rehearsalInput = text.take(500)) }
    }

    fun updatePaceMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(0.70f, 1.45f)
        _uiState.update { state ->
            state.copy(
                direction = state.direction.copy(paceMultiplier = clamped),
                lastCueFeedback = if (state.connectionState == LiveConnectionState.LIVE) {
                    "Ajustando ritmo en vivo a ${String.format(Locale.US, "%.2fx", clamped)}..."
                } else {
                    "Ritmo inicial configurado: ${String.format(Locale.US, "%.2fx", clamped)}"
                }
            )
        }
        if (_uiState.value.connectionState == LiveConnectionState.LIVE) {
            paceSyncJob?.cancel()
            paceSyncJob = viewModelScope.launch {
                delay(320L)
                val dir = _uiState.value.direction
                dispatchCueToLiveSession(
                    directive = "[DIRECCIÓN EN VIVO] Ajusta tu narración ahora mismo a estos parámetros: ${dir.toDirectiveSummary()} Continúa con este nuevo ritmo.",
                    feedbackLabel = "Ritmo en vivo: ${dir.paceLabel} (${String.format(Locale.US, "%.2fx", dir.paceMultiplier)} · ~${dir.estimatedWpm} WPM)",
                    logInTranscript = false
                )
            }
        }
    }

    fun updateEnergyLevel(energy: LiveEnergyLevel) {
        _uiState.update { state ->
            state.copy(direction = state.direction.copy(energy = energy))
        }
        if (_uiState.value.connectionState == LiveConnectionState.LIVE) {
            val dir = _uiState.value.direction
            viewModelScope.launch {
                dispatchCueToLiveSession(
                    directive = "[DIRECCIÓN EN VIVO] Cambia inmediatamente tu energía vocal a ${energy.label}: ${energy.directive}. Mantén el ritmo ${String.format(Locale.US, "%.2fx", dir.paceMultiplier)}.",
                    feedbackLabel = "Energía en vivo: ${energy.label}",
                    logInTranscript = false
                )
            }
        } else {
            _uiState.update { it.copy(lastCueFeedback = "Energía inicial: ${energy.label}") }
        }
    }

    fun updatePauseStyle(pauseStyle: LivePauseStyle) {
        _uiState.update { state ->
            state.copy(direction = state.direction.copy(pauseStyle = pauseStyle))
        }
        if (_uiState.value.connectionState == LiveConnectionState.LIVE) {
            viewModelScope.launch {
                dispatchCueToLiveSession(
                    directive = "[DIRECCIÓN EN VIVO] Ajusta la cadencia de tus pausas ahora: ${pauseStyle.directive}.",
                    feedbackLabel = "Pausas en vivo: ${pauseStyle.label}",
                    logInTranscript = false
                )
            }
        } else {
            _uiState.update { it.copy(lastCueFeedback = "Cadencia de pausas: ${pauseStyle.label}") }
        }
    }

    fun triggerCuePad(pad: LiveCuePad) {
        // Also adjust the local pace slider visually for FASTER / SLOWER pads
        val currentPace = _uiState.value.direction.paceMultiplier
        when (pad) {
            LiveCuePad.FASTER -> {
                val next = (currentPace + 0.12f).coerceAtMost(1.45f)
                _uiState.update { it.copy(direction = it.direction.copy(paceMultiplier = next)) }
            }
            LiveCuePad.SLOWER -> {
                val next = (currentPace - 0.12f).coerceAtLeast(0.70f)
                _uiState.update { it.copy(direction = it.direction.copy(paceMultiplier = next)) }
            }
            LiveCuePad.DRAMATIC_PAUSE -> {
                _uiState.update {
                    it.copy(direction = it.direction.copy(pauseStyle = LivePauseStyle.DRAMATICAS))
                }
            }
            LiveCuePad.MORE_EMOTION -> {
                _uiState.update {
                    it.copy(direction = it.direction.copy(energy = LiveEnergyLevel.ENERGICO))
                }
            }
            else -> Unit
        }

        _uiState.update { it.copy(activeCuePadId = pad.id) }
        cueResetJob?.cancel()
        cueResetJob = viewModelScope.launch {
            delay(1400L)
            _uiState.update { if (it.activeCuePadId == pad.id) it.copy(activeCuePadId = null) else it }
        }

        if (_uiState.value.connectionState != LiveConnectionState.LIVE) {
            _uiState.update {
                it.copy(lastCueFeedback = "Conecta el micrófono para enviar \"${pad.label}\" en vivo.")
            }
            return
        }

        val dirSummary = _uiState.value.direction.toDirectiveSummary()
        viewModelScope.launch {
            dispatchCueToLiveSession(
                directive = "${pad.promptDirective} ($dirSummary)",
                feedbackLabel = "Señal enviada: ${pad.label}",
                logInTranscript = true,
                transcriptLabel = "Cue de Dirección: ${pad.label}"
            )
        }
    }

    fun sendRehearsalLine() {
        val line = _uiState.value.rehearsalInput.trim()
        if (line.isBlank()) return
        if (_uiState.value.connectionState != LiveConnectionState.LIVE) {
            _uiState.update {
                it.copy(lastCueFeedback = "Inicia la sesión en vivo para ensayar esta línea con la voz IA.")
            }
            return
        }

        _uiState.update { it.copy(rehearsalInput = "") }
        val dir = _uiState.value.direction
        viewModelScope.launch {
            dispatchCueToLiveSession(
                directive = "[DIRECCIÓN EN VIVO] Narra en voz alta exactamente esta línea de guión aplicando (${dir.toDirectiveSummary()}):\n\"$line\"",
                feedbackLabel = "Ensayando línea en vivo...",
                logInTranscript = true,
                transcriptLabel = "Ensayo: \"$line\""
            )
        }
    }

    fun startLiveSession() {
        if (_uiState.value.connectionState != LiveConnectionState.IDLE) return
        val voice = _uiState.value.selectedVoice
        val initialDirection = _uiState.value.direction
        _uiState.update {
            it.copy(
                connectionState = LiveConnectionState.CONNECTING,
                errorMessage = null,
                lastCueFeedback = "Conectando Director IA con ritmo ${String.format(Locale.US, "%.2fx", initialDirection.paceMultiplier)}..."
            )
        }

        sessionJob = viewModelScope.launch {
            try {
                liveManager.startConversation(
                    voiceName = voice,
                    initialDirection = initialDirection,
                    onConnected = {
                        _uiState.update {
                            it.copy(
                                connectionState = LiveConnectionState.LIVE,
                                lastCueFeedback = "EN VIVO · Usa los controles para dirigir el ritmo en tiempo real"
                            )
                        }
                    },
                    onInputTranscript = { text ->
                        appendTranscript(isUser = true, chunk = text)
                    },
                    onOutputTranscript = { text ->
                        appendTranscript(isUser = false, chunk = text)
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live Director conversation error", e)
                _uiState.update {
                    it.copy(
                        connectionState = LiveConnectionState.IDLE,
                        errorMessage = e.localizedMessage
                            ?: "No se pudo conectar con Gemini Live (gemini-4-live)."
                    )
                }
            } finally {
                withContext(NonCancellable) {
                    liveManager.stopConversation()
                }
                _uiState.update {
                    if (it.connectionState != LiveConnectionState.IDLE) {
                        it.copy(connectionState = LiveConnectionState.IDLE)
                    } else it
                }
            }
        }
    }

    fun stopLiveSession() {
        paceSyncJob?.cancel()
        sessionJob?.cancel()
        sessionJob = null
        viewModelScope.launch {
            withContext(NonCancellable) {
                liveManager.stopConversation()
            }
            _uiState.update {
                it.copy(
                    connectionState = LiveConnectionState.IDLE,
                    lastCueFeedback = "Sesión finalizada"
                )
            }
        }
    }

    fun clearTranscripts() {
        _uiState.update { it.copy(transcripts = emptyList(), errorMessage = null) }
    }

    fun buildScriptFromTranscript(): String {
        val modelLines = _uiState.value.transcripts
            .filter { !it.isUser && !it.isDirectorCue }
            .joinToString("\n\n") { it.text.trim() }
        if (modelLines.isNotBlank()) return modelLines
        return _uiState.value.transcripts
            .filter { !it.isDirectorCue }
            .joinToString("\n") { it.text.trim() }
    }

    private suspend fun dispatchCueToLiveSession(
        directive: String,
        feedbackLabel: String,
        logInTranscript: Boolean,
        transcriptLabel: String = feedbackLabel
    ) {
        val sent = liveManager.sendLiveCue(directive)
        if (sent) {
            _uiState.update { state ->
                val updatedList = if (logInTranscript) {
                    state.transcripts + TranscriptMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = true,
                        text = transcriptLabel,
                        isDirectorCue = true
                    )
                } else state.transcripts
                state.copy(
                    lastCueFeedback = feedbackLabel,
                    transcripts = updatedList
                )
            }
        } else {
            _uiState.update {
                it.copy(lastCueFeedback = "No se pudo enviar la señal de ritmo en este momento.")
            }
        }
    }

    private fun appendTranscript(isUser: Boolean, chunk: String) {
        _uiState.update { state ->
            val current = state.transcripts.toMutableList()
            val last = current.lastOrNull()
            if (last != null && last.isUser == isUser && !last.isDirectorCue) {
                val separator = if (last.text.endsWith(" ") || chunk.startsWith(" ")) "" else " "
                current[current.lastIndex] = last.copy(text = (last.text + separator + chunk).trim())
            } else {
                current.add(
                    TranscriptMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = isUser,
                        text = chunk.trim()
                    )
                )
            }
            state.copy(transcripts = current)
        }
    }

    override fun onCleared() {
        super.onCleared()
        paceSyncJob?.cancel()
        cueResetJob?.cancel()
        sessionJob?.cancel()
        viewModelScope.launch(NonCancellable) {
            liveManager.stopConversation()
        }
    }
}
