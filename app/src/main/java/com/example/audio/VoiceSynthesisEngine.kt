package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.StudioCatalog
import com.example.model.VoiceEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.LiveServerContent
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.min

private const val TAG = "VoiceSynthesisEngine"
private const val GEMINI_VOICE_TIMEOUT_MS = 45_000L
private const val DEVICE_TTS_TIMEOUT_MS = 25_000L

data class SynthesizedAudioResult(
    val file: File,
    val durationMs: Long,
    val sampleRate: Int,
    val amplitudeEnvelope: FloatArray
)

data class PlaybackTelemetry(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val amplitude: Float = 0f
)

class VoiceSynthesisEngine(context: Context) {
    private val appContext = context.applicationContext

    private val _playbackTelemetry = MutableStateFlow(PlaybackTelemetry())
    val playbackTelemetry: StateFlow<PlaybackTelemetry> = _playbackTelemetry.asStateFlow()

    private var activePlaybackJob: Job? = null
    private var activeAudioTrack: AudioTrack? = null

    /**
     * Synthesizes expressive narration audio to a WAV file with selected voice,
     * emotion, speed (0.65..1.65), and pitch (0.65..1.50).
     */
    suspend fun synthesizeToWav(
        text: String,
        outputFile: File,
        voiceName: String,
        engine: VoiceEngine,
        emotion: String,
        speed: Float,
        pitch: Float
    ): SynthesizedAudioResult = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        require(cleanText.isNotEmpty()) { "El texto de narración no puede estar vacío." }

        val rawPcm = when (engine) {
            VoiceEngine.GEMINI_AI -> synthesizeWithGeminiVoice(
                text = cleanText,
                voiceName = voiceName,
                emotion = emotion
            )
            VoiceEngine.DEVICE_TTS -> synthesizeWithDeviceTts(
                text = cleanText,
                voiceName = voiceName,
                speed = speed,
                pitch = pitch
            )
        }

        // For Gemini AI voices, apply precise independent DSP speed & pitch modulation.
        // For Device TTS, pitch & speed were already applied natively by Android TextToSpeech.
        val finalSamples = if (engine == VoiceEngine.GEMINI_AI) {
            AudioDspProcessor.applySpeedAndPitch(
                input = rawPcm.samples,
                sampleRate = rawPcm.sampleRate,
                speed = speed,
                pitch = pitch
            )
        } else {
            rawPcm.samples
        }

        AudioDspProcessor.writeWavFile(outputFile, finalSamples, rawPcm.sampleRate, 1)
        val envelope = AudioDspProcessor.extractAmplitudeEnvelope(finalSamples, rawPcm.sampleRate)
        val durationMs = (finalSamples.size.toLong() * 1000L) / rawPcm.sampleRate.toLong()

        SynthesizedAudioResult(
            file = outputFile,
            durationMs = durationMs.coerceAtLeast(1000L),
            sampleRate = rawPcm.sampleRate,
            amplitudeEnvelope = envelope
        )
    }

    /**
     * Uses Firebase AI Logic native audio voice synthesis via gemini-4-live
     * with HD prebuilt voice selection and expressive emotion direction.
     */
    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeWithGeminiVoice(
        text: String,
        voiceName: String,
        emotion: String
    ): PcmAudioData {
        val emotionInstruction = StudioCatalog.emotionDirective(emotion)
        val liveModel = Firebase.ai.liveModel(
            modelName = "gemini-4-live",
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = Voice(voiceName.uppercase(Locale.US)))
            },
            systemInstruction = content {
                text(
                    "Eres un narrador profesional de estudio para videos de YouTube en español. " +
                        "$emotionInstruction. " +
                        "REGLA ESTRICTA: Lee ÚNICAMENTE y de forma exacta el texto que te envíe el usuario, " +
                        "sin agregar saludos, introducciones ni comentarios extra."
                )
            }
        )

        val pcmBuffer = ByteArrayOutputStream()
        var session = liveModel.connect()
        try {
            withTimeout(GEMINI_VOICE_TIMEOUT_MS) {
                session.send(
                    content("user") {
                        text("Narra exactamente este guión con emoción $emotion:\n$text")
                    }
                )
                session.receive().collect { response ->
                    if (response is LiveServerContent) {
                        val parts = response.content?.parts.orEmpty()
                        for (part in parts) {
                            if (part is InlineDataPart && part.mimeType.startsWith("audio/", ignoreCase = true)) {
                                pcmBuffer.write(part.inlineData)
                            }
                        }
                        if (response.turnComplete) {
                            throw TurnCompletedSignal()
                        }
                    }
                }
            }
        } catch (_: TurnCompletedSignal) {
            // Expected termination once audio narration turn finishes
        } catch (e: TimeoutCancellationException) {
            if (pcmBuffer.size() == 0) {
                throw IllegalStateException("La síntesis de voz IA tardó demasiado. Intenta de nuevo.")
            }
            Log.w(TAG, "Gemini voice timed out after receiving ${pcmBuffer.size()} bytes; using collected audio.")
        } catch (e: CancellationException) {
            throw e
        } finally {
            try {
                session.close()
            } catch (closeErr: Exception) {
                Log.w(TAG, "Error closing Gemini voice session", closeErr)
            }
        }

        val rawBytes = pcmBuffer.toByteArray()
        if (rawBytes.size < 64) {
            throw IllegalStateException("El motor de voz Gemini no devolvió audio. Verifica tu conexión o App Check.")
        }
        return PcmAudioData(
            samples = AudioDspProcessor.pcmBytesToShorts(rawBytes),
            sampleRate = AudioDspProcessor.DEFAULT_SAMPLE_RATE,
            channels = 1
        )
    }

    /**
     * Synthesizes voice audio locally using Android's native TextToSpeech engine
     * with pitch and speech-rate adjustments and Spanish voice selection.
     */
    private suspend fun synthesizeWithDeviceTts(
        text: String,
        voiceName: String,
        speed: Float,
        pitch: Float
    ): PcmAudioData {
        val tempFile = File(appContext.cacheDir, "tts_${UUID.randomUUID()}.wav")
        try {
            withTimeout(DEVICE_TTS_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    var tts: TextToSpeech? = null
                    val utteranceId = UUID.randomUUID().toString()
                    tts = TextToSpeech(appContext) { status ->
                        val engine = tts
                        if (status != TextToSpeech.SUCCESS || engine == null) {
                            engine?.shutdown()
                            if (cont.isActive) {
                                cont.resumeWithException(
                                    IllegalStateException("El motor de voz del dispositivo no está disponible.")
                                )
                            }
                            return@TextToSpeech
                        }

                        val spanishLocale = Locale("es", "ES")
                        val langResult = engine.setLanguage(spanishLocale)
                        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                            engine.setLanguage(Locale.getDefault())
                        }

                        // Select a matching local voice variation based on profile gender/index
                        val profile = StudioCatalog.voices.firstOrNull {
                            it.id.equals(voiceName, ignoreCase = true)
                        }
                        val availableSpanishVoices = engine.voices
                            ?.filter { it.locale.language.equals("es", ignoreCase = true) }
                            ?.sortedBy { it.name }
                            .orEmpty()
                        if (availableSpanishVoices.isNotEmpty() && profile != null) {
                            val idx = StudioCatalog.voices.indexOf(profile).coerceAtLeast(0)
                            engine.voice = availableSpanishVoices[idx % availableSpanishVoices.size]
                        }

                        engine.setSpeechRate(speed.coerceIn(0.65f, 1.65f))
                        engine.setPitch(pitch.coerceIn(0.65f, 1.50f))

                        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) {}
                            override fun onDone(id: String?) {
                                engine.shutdown()
                                if (cont.isActive) cont.resume(Unit)
                            }

                            @Deprecated("Deprecated in Android API")
                            override fun onError(id: String?) {
                                engine.shutdown()
                                if (cont.isActive) {
                                    cont.resumeWithException(
                                        IllegalStateException("Error al sintetizar voz local.")
                                    )
                                }
                            }

                            override fun onError(id: String?, errorCode: Int) {
                                engine.shutdown()
                                if (cont.isActive) {
                                    cont.resumeWithException(
                                        IllegalStateException("Error del motor TTS local (código $errorCode).")
                                    )
                                }
                            }
                        })

                        val params = Bundle()
                        val res = engine.synthesizeToFile(text, params, tempFile, utteranceId)
                        if (res != TextToSpeech.SUCCESS) {
                            engine.shutdown()
                            if (cont.isActive) {
                                cont.resumeWithException(
                                    IllegalStateException("No se pudo iniciar la síntesis de voz local.")
                                )
                            }
                        }
                    }

                    cont.invokeOnCancellation {
                        tts?.stop()
                        tts?.shutdown()
                    }
                }
            }
            return AudioDspProcessor.readWavFile(tempFile)
                ?: throw IllegalStateException("No se pudo leer el archivo WAV generado localmente.")
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    /**
     * Plays a WAV file via AudioTrack while continuously updating [playbackTelemetry]
     * with playback position and live normalized voice amplitude for lip-sync UI.
     */
    fun playWavFile(
        scope: CoroutineScope,
        wavFile: File,
        onComplete: () -> Unit = {}
    ) {
        stopPlayback()
        activePlaybackJob = scope.launch(Dispatchers.IO) {
            val audio = AudioDspProcessor.readWavFile(wavFile)
            if (audio == null || audio.samples.isEmpty()) {
                _playbackTelemetry.value = PlaybackTelemetry()
                withContext(Dispatchers.Main) { onComplete() }
                return@launch
            }

            val sampleRate = audio.sampleRate
            val totalDurationMs = audio.durationMs.coerceAtLeast(1L)
            val envelope = AudioDspProcessor.extractAmplitudeEnvelope(audio.samples, sampleRate, binMs = 40)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            activeAudioTrack = track
            try {
                track.play()
                val chunkSize = (sampleRate / 25).coerceAtLeast(512) // ~40ms chunks
                var offset = 0
                while (isActive && offset < audio.samples.size) {
                    val count = min(chunkSize, audio.samples.size - offset)
                    val written = track.write(audio.samples, offset, count)
                    if (written <= 0) break
                    offset += written

                    val posMs = (offset.toLong() * 1000L) / sampleRate.toLong()
                    val binIndex = ((posMs / 40L).toInt()).coerceIn(0, envelope.lastIndex)
                    _playbackTelemetry.value = PlaybackTelemetry(
                        isPlaying = true,
                        positionMs = posMs,
                        durationMs = totalDurationMs,
                        amplitude = envelope[binIndex]
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error during WAV playback", e)
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
                if (activeAudioTrack === track) {
                    activeAudioTrack = null
                }
                _playbackTelemetry.value = PlaybackTelemetry(
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = totalDurationMs,
                    amplitude = 0f
                )
                if (isActive) {
                    withContext(Dispatchers.Main) { onComplete() }
                }
            }
        }
    }

    fun stopPlayback() {
        activePlaybackJob?.cancel()
        activePlaybackJob = null
        try {
            activeAudioTrack?.stop()
            activeAudioTrack?.release()
        } catch (_: Exception) {
        }
        activeAudioTrack = null
        _playbackTelemetry.value = PlaybackTelemetry()
    }

    private class TurnCompletedSignal : CancellationException("Turn completed")
}
