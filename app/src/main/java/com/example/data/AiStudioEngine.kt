package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.model.SceneItem
import com.example.model.VideoAspectRatio
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiStudioEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedStoryboard(
    val title: String,
    val youtubeDescription: String,
    val youtubeTags: List<String>,
    val scenes: List<SceneItem>
)

class AiStudioEngine {

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Catchy Spanish YouTube video title (max 85 chars)"),
            "youtubeDescription" to Schema.string(description = "Engaging Spanish YouTube description (max 400 chars)"),
            "youtubeTags" to Schema.array(
                items = Schema.string(),
                description = "5 to 8 relevant YouTube SEO tags without hash symbol"
            ),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "narration" to Schema.string(description = "Exact Spanish voiceover narration lines for this scene"),
                        "visualPrompt" to Schema.string(description = "Detailed English prompt for generating the visual background artwork without text"),
                        "caption" to Schema.string(description = "Short punchy Spanish on-screen subtitle highlight (max 80 chars)"),
                        "emotion" to Schema.string(description = "Narration emotion matching one of: Entusiasta, Documental, Misterioso, Cinematográfico, Inspirador, Humorístico, Noticiero"),
                        "cameraMotion" to Schema.enumeration(
                            values = listOf("ZOOM_IN", "ZOOM_OUT", "PAN_LEFT", "PAN_RIGHT"),
                            description = "Ken Burns camera movement"
                        ),
                        "durationSec" to Schema.integer(description = "Estimated scene duration in seconds between 4 and 14")
                    )
                ),
                description = "4 to 6 sequential scenes covering the entire user script"
            )
        )
    )

    private val directorSystemInstruction = content {
        text(
            "Eres un director creativo experto en producción de videos para YouTube. " +
                "Divide el guión del usuario en 4 a 6 escenas cinematográficas manteniendo TODO su mensaje en español natural. " +
                "Cada visualPrompt debe estar en inglés detallado, sin texto dentro de la imagen, y coherente con el estilo visual elegido."
        )
    }

    private fun storyboardConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storyboardSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryStoryboardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = storyboardConfig(ThinkingLevel.LOW),
            systemInstruction = directorSystemInstruction
        )
    }

    private val fallbackStoryboardModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = storyboardConfig(ThinkingLevel.MINIMAL),
            systemInstruction = directorSystemInstruction
        )
    }

    private val landscapeImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private val portraitImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.PORTRAIT_9x16)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private val squareAvatarModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateStoryboard(
        script: String,
        visualStyle: String,
        aspectRatio: VideoAspectRatio,
        defaultEmotion: String
    ): GeneratedStoryboard {
        val prompt = buildString {
            appendLine("Convierte el siguiente guión en un storyboard estructurado para YouTube.")
            appendLine("Formato: ${aspectRatio.label}")
            appendLine("Estilo visual: $visualStyle")
            appendLine("Emoción principal deseada: $defaultEmotion")
            appendLine("Cantidad de escenas: entre 4 y 5 escenas concisas y atractivas.")
            appendLine()
            appendLine("GUIÓN DEL USUARIO:")
            appendLine(script.trim())
        }

        val jsonString = runWithFallback(
            primary = primaryStoryboardModel,
            fallback = fallbackStoryboardModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("El modelo devolvió una respuesta vacía al generar el storyboard.")
        }

        val root = JSONObject(jsonString)
        val title = root.optString("title").ifBlank { "Video de YouTube con IA" }.take(140)
        val description = root.optString("youtubeDescription").take(2000)
        val tagsArr = root.optJSONArray("youtubeTags")
        val tags = buildList {
            if (tagsArr != null) {
                for (i in 0 until minOf(tagsArr.length(), 15)) {
                    val tag = tagsArr.optString(i).trim()
                    if (tag.isNotBlank()) add(tag)
                }
            }
        }
        val scenesArr = root.getJSONArray("scenes")
        val scenes = buildList {
            for (i in 0 until minOf(scenesArr.length(), 10)) {
                val obj = scenesArr.getJSONObject(i)
                add(
                    SceneItem(
                        index = i.toLong(),
                        narration = obj.optString("narration").trim(),
                        visualPrompt = obj.optString("visualPrompt").trim(),
                        caption = obj.optString("caption").trim(),
                        emotion = obj.optString("emotion").ifBlank { defaultEmotion },
                        cameraMotion = obj.optString("cameraMotion").ifBlank { "ZOOM_IN" },
                        durationSec = obj.optLong("durationSec", 6L).coerceIn(4L, 16L)
                    )
                )
            }
        }
        if (scenes.isEmpty()) {
            throw IllegalStateException("No se pudieron extraer escenas del guión.")
        }
        return GeneratedStoryboard(
            title = title,
            youtubeDescription = description,
            youtubeTags = tags,
            scenes = scenes
        )
    }

    suspend fun generateSceneImage(
        visualPrompt: String,
        visualStyle: String,
        aspectRatio: VideoAspectRatio
    ): Bitmap {
        val model = when (aspectRatio) {
            VideoAspectRatio.LANDSCAPE_16_9 -> landscapeImageModel
            VideoAspectRatio.PORTRAIT_9_16 -> portraitImageModel
        }
        val styledPrompt = "$visualStyle style, ultra-detailed YouTube video b-roll frame, cinematic lighting, no text, no watermark, no letters: $visualPrompt"
        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            model.generateContent(styledPrompt)
        }
        val bitmap = response.candidates.firstOrNull()
            ?.content?.parts
            ?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
            ?.image
        return bitmap ?: throw IllegalStateException("El modelo de imagen no devolvió un fotograma válido.")
    }

    suspend fun generateCustomAvatar(avatarDescription: String): Bitmap {
        val prompt = "High-end 3D digital YouTube presenter avatar portrait, facing forward toward camera, chest-up framing, expressive face, studio rim lighting, clean dark broadcast backdrop, no text, no watermark: $avatarDescription"
        val response = withTimeout(IMAGE_TIMEOUT_MS) {
            squareAvatarModel.generateContent(prompt)
        }
        val bitmap = response.candidates.firstOrNull()
            ?.content?.parts
            ?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
            ?.image
        return bitmap ?: throw IllegalStateException("No se pudo generar la imagen del avatar personalizado.")
    }
}
