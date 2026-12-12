package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VideoAspectRatio(val label: String, val subtitle: String, val width: Int, val height: Int) {
    LANDSCAPE_16_9("YouTube 16:9", "Horizontal HD", 1280, 720),
    PORTRAIT_9_16("Shorts 9:16", "Vertical Reels/Shorts", 720, 1280);

    companion object {
        fun fromRaw(raw: String): VideoAspectRatio =
            entries.firstOrNull { it.name == raw } ?: LANDSCAPE_16_9
    }
}

enum class AvatarLayout(val label: String) {
    PIP_CORNER("Esquina PiP"),
    SPLIT_SCREEN("Pantalla Dividida"),
    HOST_FOCUS("Presentador"),
    HIDDEN("Sin Avatar");

    companion object {
        fun fromRaw(raw: String): AvatarLayout =
            entries.firstOrNull { it.name == raw } ?: PIP_CORNER
    }
}

enum class VoiceEngine(val label: String, val description: String) {
    GEMINI_AI("Gemini IA HD", "Voz neuronal expresiva en la nube"),
    DEVICE_TTS("Voz Dispositivo", "Motor local rápido sin espera");

    companion object {
        fun fromRaw(raw: String): VoiceEngine =
            entries.firstOrNull { it.name == raw } ?: GEMINI_AI
    }
}

enum class ProjectStatus(val label: String) {
    DRAFT("Borrador"),
    GENERATING("Generando"),
    READY("Listo");

    companion object {
        fun fromRaw(raw: String): ProjectStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

data class VoiceProfile(
    val id: String,
    val displayName: String,
    val role: String,
    val toneTag: String,
    val isFemale: Boolean
)

data class VoiceEmotion(
    val id: String,
    val label: String,
    val promptDirective: String
)

data class AvatarPreset(
    val id: String,
    val name: String,
    val role: String,
    @DrawableRes val drawableRes: Int?,
    val localFilePath: String? = null
)

data class ScriptTemplate(
    val id: String,
    val title: String,
    val badge: String,
    val aspectRatio: VideoAspectRatio,
    val visualStyle: String,
    val emotion: String,
    val script: String
)

object StudioCatalog {
    val voices: List<VoiceProfile> = listOf(
        VoiceProfile("Kore", "Kore", "Clara y Profesional", "Femenina", true),
        VoiceProfile("Puck", "Puck", "Dinámica YouTuber", "Masculina", false),
        VoiceProfile("Charon", "Charon", "Profunda Documental", "Masculina", false),
        VoiceProfile("Aoede", "Aoede", "Cálida y Narrativa", "Femenina", true),
        VoiceProfile("Fenrir", "Fenrir", "Épica Cinematográfica", "Masculina", false),
        VoiceProfile("Leda", "Leda", "Juvenil y Entusiasta", "Femenina", true),
        VoiceProfile("Orus", "Orus", "Seria e Informativa", "Masculina", false),
        VoiceProfile("Zephyr", "Zephyr", "Fresca y Moderna", "Neutra", true)
    )

    val emotions: List<VoiceEmotion> = listOf(
        VoiceEmotion(
            id = "Entusiasta",
            label = "Entusiasta",
            promptDirective = "Habla en español con energía vibrante, entusiasmo contagioso de creador de YouTube y ritmo dinámico"
        ),
        VoiceEmotion(
            id = "Documental",
            label = "Documental",
            promptDirective = "Narra en español con tono sereno, envolvente y autoritario de documental cinematográfico"
        ),
        VoiceEmotion(
            id = "Misterioso",
            label = "Misterioso",
            promptDirective = "Narra en español con suspenso, pausas dramáticas y tono intrigante de misterio"
        ),
        VoiceEmotion(
            id = "Cinematográfico",
            label = "Cinematográfico",
            promptDirective = "Narra en español con voz épica, emotiva y grandiosa como tráiler de cine"
        ),
        VoiceEmotion(
            id = "Inspirador",
            label = "Inspirador",
            promptDirective = "Habla en español con calidez motivadora, cercanía emocional y convicción inspiradora"
        ),
        VoiceEmotion(
            id = "Humorístico",
            label = "Humorístico",
            promptDirective = "Habla en español con chispa divertida, tono juguetón y ritmo ágil de comedia"
        ),
        VoiceEmotion(
            id = "Noticiero",
            label = "Noticiero",
            promptDirective = "Habla en español con dicción precisa, clara y objetiva estilo presentador de noticias"
        )
    )

    val visualStyles: List<String> = listOf(
        "Cinematográfico",
        "3D Studio",
        "Anime / Ilustrado",
        "Documental",
        "Cyberpunk"
    )

    val presetAvatars: List<AvatarPreset> = listOf(
        AvatarPreset("avatar_sofia", "Sofía", "Tech & Lifestyle", R.drawable.img_avatar_sofia_1797113982789),
        AvatarPreset("avatar_mateo", "Mateo", "Documental", R.drawable.img_avatar_mateo_1797113983530),
        AvatarPreset("avatar_nova", "Nova", "Cyber IA", R.drawable.img_avatar_nova_1797113982405),
        AvatarPreset("avatar_elena", "Elena", "Ciencia 3D", R.drawable.img_avatar_elena_1797113986483)
    )

    val scriptTemplates: List<ScriptTemplate> = listOf(
        ScriptTemplate(
            id = "tpl_ai",
            title = "3 Secretos de la IA en 2026",
            badge = "Tech Viral",
            aspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
            visualStyle = "Cinematográfico",
            emotion = "Entusiasta",
            script = "¿Sabías que hoy puedes crear un estudio de cine entero desde tu bolsillo? Bienvenidos al canal. Hoy te revelo tres secretos de la inteligencia artificial que están cambiando YouTube para siempre. Primero: los guiones visuales automatizados que transforman ideas en escenas épicas en segundos. Segundo: las voces neuronales con emoción real, capaces de sonar misteriosas, cómicas o cinematográficas al instante. Y tercero: los avatares digitales interactivos que presentan tu contenido con estilo profesional. Suscríbete ahora si quieres dominar el futuro del contenido."
        ),
        ScriptTemplate(
            id = "tpl_mystery",
            title = "El Enigma del Océano Profundo",
            badge = "Misterio",
            aspectRatio = VideoAspectRatio.PORTRAIT_9_16,
            visualStyle = "Documental",
            emotion = "Misterioso",
            script = "A más de cuatro mil metros bajo el océano, la luz del sol jamás ha llegado. Sin embargo, en esa oscuridad absoluta, criaturas bioluminiscentes iluminan ciudades submarinas que recién estamos descubriendo. Los científicos registraron sonidos inexplicables provenientes de la fosa abisal. ¿Qué secretos esconde todavía el noventa por ciento inexplorado de nuestros mares? Quédate hasta el final para descubrirlo."
        ),
        ScriptTemplate(
            id = "tpl_productivity",
            title = "Rutina Creativa en 60 Segundos",
            badge = "Shorts",
            aspectRatio = VideoAspectRatio.PORTRAIT_9_16,
            visualStyle = "3D Studio",
            emotion = "Inspirador",
            script = "Si sientes que nunca te alcanza el tiempo para grabar tus videos, escucha esta regla de oro. Dedica los primeros quince minutos del día únicamente a escribir un gancho poderoso. Luego divide tu mensaje en cuatro escenas claras con un cierre memorable. La constancia siempre supera a la perfección. Empieza hoy mismo y publica tu próximo video."
        )
    )

    fun emotionDirective(emotionId: String): String =
        emotions.firstOrNull { it.id.equals(emotionId, ignoreCase = true) }?.promptDirective
            ?: emotions.first().promptDirective

    fun findAvatar(avatarId: String, customAvatarPath: String? = null): AvatarPreset {
        presetAvatars.firstOrNull { it.id == avatarId }?.let { return it }
        return AvatarPreset(
            id = avatarId,
            name = "Avatar IA",
            role = "Personalizado",
            drawableRes = null,
            localFilePath = customAvatarPath
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SceneItem(
    val index: Long = 0L,
    val narration: String = "",
    val visualPrompt: String = "",
    val caption: String = "",
    val emotion: String = "Entusiasta",
    val cameraMotion: String = "ZOOM_IN",
    val durationSec: Long = 6L
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "index" to index,
        "narration" to narration.take(1500),
        "visualPrompt" to visualPrompt.take(800),
        "caption" to caption.take(160),
        "emotion" to emotion.take(40),
        "cameraMotion" to cameraMotion.take(30),
        "durationSec" to durationSec.coerceIn(2L, 60L)
    )

    companion object {
        fun fromMap(raw: Map<*, *>): SceneItem = SceneItem(
            index = (raw["index"] as? Number)?.toLong() ?: 0L,
            narration = (raw["narration"] as? String).orEmpty(),
            visualPrompt = (raw["visualPrompt"] as? String).orEmpty(),
            caption = (raw["caption"] as? String).orEmpty(),
            emotion = (raw["emotion"] as? String)?.ifBlank { "Entusiasta" } ?: "Entusiasta",
            cameraMotion = (raw["cameraMotion"] as? String)?.ifBlank { "ZOOM_IN" } ?: "ZOOM_IN",
            durationSec = (raw["durationSec"] as? Number)?.toLong()?.coerceIn(2L, 60L) ?: 6L
        )
    }
}

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val script: String = "",
    val aspectRatio: String = VideoAspectRatio.LANDSCAPE_16_9.name,
    val visualStyle: String = "Cinematográfico",
    val avatarId: String = "avatar_sofia",
    val avatarLayout: String = AvatarLayout.PIP_CORNER.name,
    val voiceName: String = "Kore",
    val voiceEngine: String = VoiceEngine.GEMINI_AI.name,
    val voiceEmotion: String = "Entusiasta",
    val voiceSpeed: Double = 1.0,
    val voicePitch: Double = 1.0,
    val youtubeDescription: String = "",
    val youtubeTags: List<String> = emptyList(),
    val scenes: List<SceneItem> = emptyList(),
    val status: String = ProjectStatus.DRAFT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedAspectRatio: VideoAspectRatio get() = VideoAspectRatio.fromRaw(aspectRatio)
    val parsedAvatarLayout: AvatarLayout get() = AvatarLayout.fromRaw(avatarLayout)
    val parsedVoiceEngine: VoiceEngine get() = VoiceEngine.fromRaw(voiceEngine)
    val parsedStatus: ProjectStatus get() = ProjectStatus.fromRaw(status)
}
