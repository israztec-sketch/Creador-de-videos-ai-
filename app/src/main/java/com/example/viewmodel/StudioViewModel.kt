package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioDspProcessor
import com.example.audio.PlaybackTelemetry
import com.example.audio.VoiceSynthesisEngine
import com.example.data.AiStudioEngine
import com.example.data.LocalMediaStore
import com.example.data.ProjectRepository
import com.example.model.AvatarLayout
import com.example.model.AvatarPreset
import com.example.model.ProjectStatus
import com.example.model.SceneItem
import com.example.model.StudioCatalog
import com.example.model.VideoAspectRatio
import com.example.model.VideoProject
import com.example.model.VoiceEngine
import com.example.video.ExportedVideoResult
import com.example.video.VideoExportEngine
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private const val TAG = "StudioViewModel"

sealed interface ProjectsUiState {
    data object Loading : ProjectsUiState
    data class Success(val projects: List<VideoProject>) : ProjectsUiState
    data class Error(val message: String) : ProjectsUiState
}

data class StudioDraftState(
    val script: String = StudioCatalog.scriptTemplates.first().script,
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.LANDSCAPE_16_9,
    val visualStyle: String = "Cinematográfico",
    val avatarId: String = "avatar_sofia",
    val avatarLayout: AvatarLayout = AvatarLayout.PIP_CORNER,
    val voiceName: String = "Kore",
    val voiceEngine: VoiceEngine = VoiceEngine.GEMINI_AI,
    val voiceEmotion: String = "Entusiasta",
    val voiceSpeed: Float = 1.0f,
    val voicePitch: Float = 1.0f
)

data class GenerationProgressState(
    val isGenerating: Boolean = false,
    val progress: Float = 0f,
    val stepLabel: String = "",
    val detailLabel: String = "",
    val errorMessage: String? = null
)

data class ExportUiState(
    val isExporting: Boolean = false,
    val progress: Float = 0f,
    val statusText: String = "",
    val result: ExportedVideoResult? = null,
    val errorMessage: String? = null
)

data class VoicePreviewUiState(
    val isSynthesizing: Boolean = false,
    val errorMessage: String? = null
)

data class CustomAvatarUiState(
    val isGenerating: Boolean = false,
    val errorMessage: String? = null
)

class StudioViewModel(
    private val repository: ProjectRepository,
    private val mediaStore: LocalMediaStore,
    private val aiEngine: AiStudioEngine,
    private val voiceEngine: VoiceSynthesisEngine,
    private val exportEngine: VideoExportEngine,
    private val currentUserId: String
) : ViewModel() {

    val projectsState: StateFlow<ProjectsUiState> = repository.observeProjects(currentUserId)
        .map<List<VideoProject>, ProjectsUiState> { ProjectsUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing projects", rootError)
            emit(ProjectsUiState.Error(rootError.message ?: "No se pudieron cargar tus proyectos."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ProjectsUiState.Loading
        )

    private val _draft = MutableStateFlow(StudioDraftState())
    val draft: StateFlow<StudioDraftState> = _draft.asStateFlow()

    private val _generation = MutableStateFlow(GenerationProgressState())
    val generation: StateFlow<GenerationProgressState> = _generation.asStateFlow()

    private val _voicePreview = MutableStateFlow(VoicePreviewUiState())
    val voicePreview: StateFlow<VoicePreviewUiState> = _voicePreview.asStateFlow()

    private val _customAvatarState = MutableStateFlow(CustomAvatarUiState())
    val customAvatarState: StateFlow<CustomAvatarUiState> = _customAvatarState.asStateFlow()

    private val _customAvatars = MutableStateFlow<List<AvatarPreset>>(emptyList())
    val customAvatars: StateFlow<List<AvatarPreset>> = _customAvatars.asStateFlow()

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

    private val _exportState = MutableStateFlow(ExportUiState())
    val exportState: StateFlow<ExportUiState> = _exportState.asStateFlow()

    private val _mediaRefreshToken = MutableStateFlow(0L)
    val mediaRefreshToken: StateFlow<Long> = _mediaRefreshToken.asStateFlow()

    private val _sceneActionMessage = MutableStateFlow<String?>(null)
    val sceneActionMessage: StateFlow<String?> = _sceneActionMessage.asStateFlow()

    private val _isSceneUpdating = MutableStateFlow(false)
    val isSceneUpdating: StateFlow<Boolean> = _isSceneUpdating.asStateFlow()

    val playbackTelemetry: StateFlow<PlaybackTelemetry> = voiceEngine.playbackTelemetry

    init {
        refreshCustomAvatars()
    }

    fun refreshCustomAvatars() {
        val loaded = mediaStore.listCustomAvatarIds().mapIndexed { idx, (id, path) ->
            AvatarPreset(
                id = id,
                name = "Avatar IA ${idx + 1}",
                role = "Creado por ti",
                drawableRes = null,
                localFilePath = path
            )
        }
        _customAvatars.value = loaded
    }

    fun updateScript(script: String) {
        _draft.update { it.copy(script = script.take(10000)) }
    }

    fun applyTemplate(templateId: String) {
        val tpl = StudioCatalog.scriptTemplates.firstOrNull { it.id == templateId } ?: return
        _draft.update {
            it.copy(
                script = tpl.script,
                aspectRatio = tpl.aspectRatio,
                visualStyle = tpl.visualStyle,
                voiceEmotion = tpl.emotion
            )
        }
    }

    fun updateAspectRatio(ratio: VideoAspectRatio) {
        _draft.update { it.copy(aspectRatio = ratio) }
    }

    fun updateVisualStyle(style: String) {
        _draft.update { it.copy(visualStyle = style) }
    }

    fun updateAvatar(avatarId: String) {
        _draft.update { it.copy(avatarId = avatarId) }
    }

    fun updateAvatarLayout(layout: AvatarLayout) {
        _draft.update { it.copy(avatarLayout = layout) }
    }

    fun updateVoiceName(voiceName: String) {
        _draft.update { it.copy(voiceName = voiceName) }
    }

    fun updateVoiceEngine(engine: VoiceEngine) {
        _draft.update { it.copy(voiceEngine = engine) }
    }

    fun updateVoiceEmotion(emotion: String) {
        _draft.update { it.copy(voiceEmotion = emotion) }
    }

    fun updateVoiceSpeed(speed: Float) {
        _draft.update { it.copy(voiceSpeed = speed.coerceIn(0.70f, 1.50f)) }
    }

    fun updateVoicePitch(pitch: Float) {
        _draft.update { it.copy(voicePitch = pitch.coerceIn(0.75f, 1.35f)) }
    }

    fun selectProject(projectId: String?) {
        stopAudioPlayback()
        _activeProjectId.value = projectId
        _exportState.value = ExportUiState()
        _sceneActionMessage.value = null
    }

    fun clearGenerationError() {
        _generation.update { it.copy(errorMessage = null) }
    }

    fun clearSceneActionMessage() {
        _sceneActionMessage.value = null
    }

    fun clearExportState() {
        _exportState.value = ExportUiState()
    }

    fun previewCurrentVoice() {
        val cfg = _draft.value
        if (_voicePreview.value.isSynthesizing) return
        stopAudioPlayback()
        viewModelScope.launch {
            _voicePreview.value = VoicePreviewUiState(isSynthesizing = true)
            try {
                val sampleLine = when (cfg.voiceEmotion) {
                    "Misterioso" -> "Algo extraordinario se esconde detrás de esta historia... y hoy vamos a revelarlo."
                    "Documental" -> "A través del tiempo, la innovación ha transformado por completo la forma en que contamos historias."
                    "Cinematográfico" -> "Prepárate para un viaje inolvidable donde cada escena cobra vida propia."
                    "Humorístico" -> "¡Oye! Si todavía editas videos a mano por horas, tienes que ver este truco increíble."
                    "Inspirador" -> "Tu próxima gran idea merece ser escuchada por millones de personas en todo el mundo."
                    "Noticiero" -> "Última hora en el estudio: la producción automatizada de video alcanza un nuevo nivel."
                    else -> "¡Hola creadores! Hoy vamos a transformar tu guión en un video increíble para YouTube."
                }
                val file = mediaStore.previewAudioFile("preview_${cfg.voiceName}_${System.currentTimeMillis()}")
                voiceEngine.synthesizeToWav(
                    text = sampleLine,
                    outputFile = file,
                    voiceName = cfg.voiceName,
                    engine = cfg.voiceEngine,
                    emotion = cfg.voiceEmotion,
                    speed = cfg.voiceSpeed,
                    pitch = cfg.voicePitch
                )
                _voicePreview.value = VoicePreviewUiState(isSynthesizing = false)
                voiceEngine.playWavFile(viewModelScope, file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice preview failed", e)
                _voicePreview.value = VoicePreviewUiState(
                    isSynthesizing = false,
                    errorMessage = e.localizedMessage ?: "No se pudo reproducir la muestra de voz."
                )
            }
        }
    }

    fun generateCustomAvatar(description: String, onCreated: () -> Unit = {}) {
        val cleanDesc = description.trim()
        if (cleanDesc.isBlank() || _customAvatarState.value.isGenerating) return
        viewModelScope.launch {
            _customAvatarState.value = CustomAvatarUiState(isGenerating = true)
            try {
                val bitmap = aiEngine.generateCustomAvatar(cleanDesc)
                val avatarId = "custom_${UUID.randomUUID().toString().take(8)}"
                val file = mediaStore.customAvatarFile(avatarId)
                mediaStore.saveBitmap(file, bitmap)
                bitmap.recycle()
                refreshCustomAvatars()
                _draft.update { it.copy(avatarId = avatarId) }
                _customAvatarState.value = CustomAvatarUiState(isGenerating = false)
                onCreated()
            } catch (e: TimeoutCancellationException) {
                _customAvatarState.value = CustomAvatarUiState(
                    isGenerating = false,
                    errorMessage = "La generación del avatar tardó demasiado (60s). Intenta de nuevo."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Custom avatar generation failed", e)
                _customAvatarState.value = CustomAvatarUiState(
                    isGenerating = false,
                    errorMessage = e.localizedMessage ?: "Error al crear avatar con IA."
                )
            }
        }
    }

    fun clearCustomAvatarError() {
        _customAvatarState.update { it.copy(errorMessage = null) }
    }

    /**
     * Full automated YouTube video pipeline:
     * 1. Gemini 4 Hydrogen -> Storyboard JSON (title, SEO, scenes)
     * 2. Gemini Nano Banana 2.1 -> Scene Visuals (16:9 or 9:16)
     * 3. Advanced Voice Engine (Gemini HD / Device TTS + DSP Speed & Pitch) -> Scene WAVs
     * 4. Save project to Firebase Firestore -> Open interactive Video Player
     */
    fun generateVideoFromDraft(onProjectReady: (String) -> Unit) {
        val cfg = _draft.value
        val cleanScript = cfg.script.trim()
        if (cleanScript.length < 15) {
            _generation.value = GenerationProgressState(
                errorMessage = "Escribe un guión más completo (mínimo 15 caracteres) para generar escenas."
            )
            return
        }
        if (_generation.value.isGenerating) return
        stopAudioPlayback()

        viewModelScope.launch {
            _generation.value = GenerationProgressState(
                isGenerating = true,
                progress = 0.06f,
                stepLabel = "Paso 1/4 · Dirección de Guión IA",
                detailLabel = "Dividiendo tu guión en escenas, subtítulos y metadatos YouTube..."
            )

            try {
                // Step 1: Generate structured storyboard
                val storyboard = aiEngine.generateStoryboard(
                    script = cleanScript,
                    visualStyle = cfg.visualStyle,
                    aspectRatio = cfg.aspectRatio,
                    defaultEmotion = cfg.voiceEmotion
                )

                val projectId = "proj_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                val totalScenes = storyboard.scenes.size
                val updatedScenes = storyboard.scenes.toMutableList()
                val partialWarnings = mutableListOf<String>()

                // Step 2: Generate visuals for each scene with Gemini Nano Banana 2.1
                for (i in 0 until totalScenes) {
                    val scene = updatedScenes[i]
                    val pct = 0.16f + 0.44f * (i.toFloat() / totalScenes.toFloat())
                    _generation.value = GenerationProgressState(
                        isGenerating = true,
                        progress = pct,
                        stepLabel = "Paso 2/4 · Escenas Visuales IA (${i + 1}/$totalScenes)",
                        detailLabel = scene.caption.ifBlank { "Renderizando escena ${i + 1}..." }
                    )
                    val bitmap = aiEngine.generateSceneImage(
                        visualPrompt = scene.visualPrompt,
                        visualStyle = cfg.visualStyle,
                        aspectRatio = cfg.aspectRatio
                    )
                    val imgFile = mediaStore.sceneImageFile(projectId, i)
                    mediaStore.saveBitmap(imgFile, bitmap)
                    bitmap.recycle()
                }

                // Step 3: Synthesize narration voiceover for each scene
                for (i in 0 until totalScenes) {
                    val scene = updatedScenes[i]
                    val pct = 0.62f + 0.28f * (i.toFloat() / totalScenes.toFloat())
                    _generation.value = GenerationProgressState(
                        isGenerating = true,
                        progress = pct,
                        stepLabel = "Paso 3/4 · Narración de Voz (${i + 1}/$totalScenes)",
                        detailLabel = "Voz ${cfg.voiceName} · ${scene.emotion} · ${String.format("%.2fx", cfg.voiceSpeed)}"
                    )
                    val wavFile = mediaStore.sceneAudioFile(projectId, i)
                    val audioResult = voiceEngine.synthesizeToWav(
                        text = scene.narration.ifBlank { scene.caption },
                        outputFile = wavFile,
                        voiceName = cfg.voiceName,
                        engine = cfg.voiceEngine,
                        emotion = scene.emotion.ifBlank { cfg.voiceEmotion },
                        speed = cfg.voiceSpeed,
                        pitch = cfg.voicePitch
                    )
                    val actualSec = ((audioResult.durationMs + 500L) / 1000L).coerceIn(2L, 60L)
                    updatedScenes[i] = scene.copy(durationSec = actualSec)
                }

                // Step 4: Persist project to Firestore
                _generation.value = GenerationProgressState(
                    isGenerating = true,
                    progress = 0.94f,
                    stepLabel = "Paso 4/4 · Guardando en la Nube",
                    detailLabel = "Sincronizando proyecto en tu biblioteca de CineGuion..."
                )

                val project = VideoProject(
                    id = projectId,
                    userId = currentUserId,
                    title = storyboard.title,
                    script = cleanScript,
                    aspectRatio = cfg.aspectRatio.name,
                    visualStyle = cfg.visualStyle,
                    avatarId = cfg.avatarId,
                    avatarLayout = cfg.avatarLayout.name,
                    voiceName = cfg.voiceName,
                    voiceEngine = cfg.voiceEngine.name,
                    voiceEmotion = cfg.voiceEmotion,
                    voiceSpeed = cfg.voiceSpeed.toDouble(),
                    voicePitch = cfg.voicePitch.toDouble(),
                    youtubeDescription = storyboard.youtubeDescription,
                    youtubeTags = storyboard.youtubeTags,
                    scenes = updatedScenes,
                    status = ProjectStatus.READY.name
                )

                val saveResult = repository.createProject(project)
                saveResult.getOrElse { throw it }

                _mediaRefreshToken.value = System.currentTimeMillis()
                _generation.value = GenerationProgressState(isGenerating = false, progress = 1f)
                if (partialWarnings.isNotEmpty()) {
                    _sceneActionMessage.value = partialWarnings.joinToString("\n")
                }
                _activeProjectId.value = projectId
                onProjectReady(projectId)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Video generation timed out", e)
                _generation.value = GenerationProgressState(
                    isGenerating = false,
                    errorMessage = "La generación excedió el tiempo de espera. Intenta de nuevo."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video generation failed", e)
                _generation.value = GenerationProgressState(
                    isGenerating = false,
                    errorMessage = e.localizedMessage ?: "No se pudo completar la generación del video."
                )
            }
        }
    }

    fun playSceneAudio(projectId: String, sceneIndex: Int, onComplete: () -> Unit) {
        val wavFile = mediaStore.sceneAudioFile(projectId, sceneIndex)
        if (wavFile.exists()) {
            voiceEngine.playWavFile(viewModelScope, wavFile, onComplete)
        } else {
            onComplete()
        }
    }

    fun stopAudioPlayback() {
        voiceEngine.stopPlayback()
    }

    fun getSceneImageFile(projectId: String, sceneIndex: Int): File =
        mediaStore.sceneImageFile(projectId, sceneIndex)

    fun getSceneAudioFile(projectId: String, sceneIndex: Int): File =
        mediaStore.sceneAudioFile(projectId, sceneIndex)

    fun getCustomAvatarPath(avatarId: String): String? {
        val file = mediaStore.customAvatarFile(avatarId)
        return if (file.exists()) file.absolutePath else null
    }

    fun getSceneDurationMs(projectId: String, sceneIndex: Int, fallbackSec: Long): Long {
        val file = mediaStore.sceneAudioFile(projectId, sceneIndex)
        val audio = AudioDspProcessor.readWavFile(file)
        return (audio?.durationMs ?: (fallbackSec * 1000L)).coerceAtLeast(1500L)
    }

    /**
     * Updates a scene's narration / caption / emotion and re-synthesizes its voice audio.
     */
    fun updateAndResynthesizeScene(
        project: VideoProject,
        sceneIndex: Int,
        newNarration: String,
        newCaption: String,
        newEmotion: String,
        newVoiceName: String,
        newVoiceEngine: VoiceEngine,
        newSpeed: Float,
        newPitch: Float
    ) {
        if (_isSceneUpdating.value || sceneIndex !in project.scenes.indices) return
        stopAudioPlayback()
        viewModelScope.launch {
            _isSceneUpdating.value = true
            _sceneActionMessage.value = "Regenerando voz de escena ${sceneIndex + 1}..."
            try {
                val wavFile = mediaStore.sceneAudioFile(project.id, sceneIndex)
                val audioResult = voiceEngine.synthesizeToWav(
                    text = newNarration.trim().ifBlank { newCaption.trim() },
                    outputFile = wavFile,
                    voiceName = newVoiceName,
                    engine = newVoiceEngine,
                    emotion = newEmotion,
                    speed = newSpeed,
                    pitch = newPitch
                )
                val durationSec = ((audioResult.durationMs + 500L) / 1000L).coerceIn(2L, 60L)
                val updatedScenes = project.scenes.toMutableList()
                updatedScenes[sceneIndex] = updatedScenes[sceneIndex].copy(
                    narration = newNarration.trim(),
                    caption = newCaption.trim(),
                    emotion = newEmotion,
                    durationSec = durationSec
                )
                val updatedProject = project.copy(
                    voiceName = newVoiceName,
                    voiceEngine = newVoiceEngine.name,
                    voiceEmotion = newEmotion,
                    voiceSpeed = newSpeed.toDouble(),
                    voicePitch = newPitch.toDouble(),
                    scenes = updatedScenes
                )
                repository.updateProject(updatedProject).getOrElse { throw it }
                _mediaRefreshToken.value = System.currentTimeMillis()
                _sceneActionMessage.value = "Escena ${sceneIndex + 1} actualizada con nueva voz."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene voice update failed", e)
                _sceneActionMessage.value = "Error: ${e.localizedMessage ?: "No se pudo actualizar la escena."}"
            } finally {
                _isSceneUpdating.value = false
            }
        }
    }

    fun regenerateSceneImage(project: VideoProject, sceneIndex: Int, newPrompt: String) {
        if (_isSceneUpdating.value || sceneIndex !in project.scenes.indices) return
        viewModelScope.launch {
            _isSceneUpdating.value = true
            _sceneActionMessage.value = "Generando nueva imagen IA para escena ${sceneIndex + 1}..."
            try {
                val bitmap = aiEngine.generateSceneImage(
                    visualPrompt = newPrompt.trim(),
                    visualStyle = project.visualStyle,
                    aspectRatio = project.parsedAspectRatio
                )
                val imgFile = mediaStore.sceneImageFile(project.id, sceneIndex)
                mediaStore.saveBitmap(imgFile, bitmap)
                bitmap.recycle()

                val updatedScenes = project.scenes.toMutableList()
                updatedScenes[sceneIndex] = updatedScenes[sceneIndex].copy(visualPrompt = newPrompt.trim())
                repository.updateProject(project.copy(scenes = updatedScenes)).getOrElse { throw it }
                _mediaRefreshToken.value = System.currentTimeMillis()
                _sceneActionMessage.value = "Imagen de escena ${sceneIndex + 1} regenerada."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene image regeneration failed", e)
                _sceneActionMessage.value = "Error al generar imagen: ${e.localizedMessage ?: "intenta de nuevo"}"
            } finally {
                _isSceneUpdating.value = false
            }
        }
    }

    fun updateProjectAvatarAndLayout(project: VideoProject, avatarId: String, layout: AvatarLayout) {
        viewModelScope.launch {
            val res = repository.updateProject(
                project.copy(avatarId = avatarId, avatarLayout = layout.name)
            )
            if (res.isFailure) {
                _sceneActionMessage.value = res.exceptionOrNull()?.localizedMessage
                    ?: "No se pudo actualizar el avatar."
            }
        }
    }

    fun exportProjectMp4(project: VideoProject) {
        if (_exportState.value.isExporting) return
        stopAudioPlayback()
        viewModelScope.launch {
            _exportState.value = ExportUiState(
                isExporting = true,
                progress = 0.02f,
                statusText = "Iniciando motor de renderizado MP4..."
            )
            try {
                val result = exportEngine.exportProjectToMp4(project) { progress, text ->
                    _exportState.update {
                        it.copy(isExporting = true, progress = progress, statusText = text)
                    }
                }
                _exportState.value = ExportUiState(
                    isExporting = false,
                    progress = 1f,
                    statusText = "¡Video listo en Movies/CineGuion!",
                    result = result
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "MP4 export failed", e)
                _exportState.value = ExportUiState(
                    isExporting = false,
                    errorMessage = e.localizedMessage ?: "Error al exportar el video MP4."
                )
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            if (_activeProjectId.value == projectId) {
                selectProject(null)
            }
            val res = repository.deleteProject(projectId)
            if (res.isSuccess) {
                withContext(Dispatchers.IO) {
                    mediaStore.deleteProjectMedia(projectId)
                }
            } else {
                _sceneActionMessage.value = res.exceptionOrNull()?.localizedMessage
                    ?: "No se pudo eliminar el proyecto."
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.stopPlayback()
    }
}
