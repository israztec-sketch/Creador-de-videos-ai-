package com.example.audio

import android.annotation.SuppressLint
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import java.util.Locale

private const val TAG = "LiveDirectorManager"

data class TranscriptMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isDirectorCue: Boolean = false
)

enum class LiveEnergyLevel(val label: String, val directive: String, val mappedEmotion: String) {
    INTIMO("Íntimo", "voz suave, cercana, susurrada e introspectiva", "Misterioso"),
    EQUILIBRADO("Natural", "voz clara, cálida y natural de conversación", "Documental"),
    ENERGICO("Enérgico", "voz vibrante, entusiasta y de alto impacto tipo YouTube", "Entusiasta"),
    EPICO("Épico", "voz poderosa, dramática y cinematográfica tipo tráiler", "Cinematográfico")
}

enum class LivePauseStyle(val label: String, val directive: String) {
    FLUIDO("Fluido", "mantén transiciones continuas y ágiles sin pausas largas"),
    CORTAS("Respiro", "incluye breves pausas naturales al final de cada idea"),
    DRAMATICAS("Dramáticas", "inserta pausas dramáticas marcadas antes de frases clave para crear tensión")
}

data class LiveDirectionSettings(
    val paceMultiplier: Float = 1.0f,
    val energy: LiveEnergyLevel = LiveEnergyLevel.ENERGICO,
    val pauseStyle: LivePauseStyle = LivePauseStyle.CORTAS
) {
    val estimatedWpm: Int get() = (150f * paceMultiplier).toInt()

    val paceLabel: String
        get() = when {
            paceMultiplier < 0.85f -> "Pausado"
            paceMultiplier <= 1.10f -> "Natural"
            paceMultiplier <= 1.28f -> "Ágil"
            else -> "Viral Rápido"
        }

    fun toDirectiveSummary(): String =
        "Ritmo: $paceLabel (${String.format(Locale.US, "%.2fx", paceMultiplier)}, ~$estimatedWpm palabras/min); " +
            "Energía: ${energy.directive}; " +
            "Cadencia de pausas: ${pauseStyle.directive}."
}

/**
 * Manages real-time bidirectional voice conversations using Gemini Live API (`gemini-4-live`)
 * through Firebase AI Logic, with real-time director pacing & cue steering mid-session.
 */
@OptIn(PublicPreviewAPI::class)
class LiveDirectorManager {
    private var activeSession: LiveSession? = null

    @SuppressLint("MissingPermission")
    suspend fun startConversation(
        voiceName: String,
        initialDirection: LiveDirectionSettings,
        onConnected: () -> Unit,
        onInputTranscript: (String) -> Unit,
        onOutputTranscript: (String) -> Unit
    ) {
        stopConversation()

        val liveModel = Firebase.ai.liveModel(
            modelName = "gemini-4-live",
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = Voice(voiceName.uppercase(Locale.US)))
                inputAudioTranscription = AudioTranscriptionConfig()
                outputAudioTranscription = AudioTranscriptionConfig()
            },
            systemInstruction = content {
                text(
                    "Eres el Director y Narrador de Voz en Vivo de CineGuion, un estudio profesional de YouTube. " +
                        "Habla siempre en español. " +
                        "PARÁMETROS DE DIRECCIÓN INICIALES: ${initialDirection.toDirectiveSummary()} " +
                        "REGLA DE CONTROL EN TIEMPO REAL: El usuario puede enviarte instrucciones etiquetadas con [DIRECCIÓN EN VIVO] " +
                        "para cambiar inmediatamente tu velocidad de habla, pausas dramáticas o energía vocal. " +
                        "Cuando recibas una etiqueta [DIRECCIÓN EN VIVO], obedece ese ajuste de ritmo de forma inmediata y perceptible en tu voz, " +
                        "sin explicar reglas técnicas ni leer la etiqueta en voz alta."
                )
            }
        )

        val session = liveModel.connect()
        activeSession = session
        onConnected()

        try {
            session.startAudioConversation(
                transcriptHandler = { inputTranscription, outputTranscription ->
                    inputTranscription?.text?.takeIf { it.isNotBlank() }?.let(onInputTranscript)
                    outputTranscription?.text?.takeIf { it.isNotBlank() }?.let(onOutputTranscript)
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Live audio conversation ended with error", e)
            throw e
        }
    }

    /**
     * Sends a real-time pacing, emotion, pause, or rehearsal cue directly into the live session.
     */
    suspend fun sendLiveCue(directiveText: String): Boolean {
        val session = activeSession ?: return false
        return try {
            session.send(
                content("user") {
                    text(directiveText)
                }
            )
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to send live direction cue", e)
            false
        }
    }

    suspend fun stopConversation() {
        val session = activeSession
        activeSession = null
        if (session != null) {
            try {
                session.stopAudioConversation()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping audio conversation", e)
            }
            try {
                session.close()
            } catch (e: Exception) {
                Log.w(TAG, "Error closing live session", e)
            }
        }
    }
}
