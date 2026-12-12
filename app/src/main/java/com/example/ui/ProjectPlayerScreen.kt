package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.model.AvatarLayout
import com.example.model.SceneItem
import com.example.model.StudioCatalog
import com.example.model.VideoAspectRatio
import com.example.model.VideoProject
import com.example.model.VoiceEngine
import com.example.ui.theme.CinemaViolet
import com.example.ui.theme.CinematicBackdrop
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.TimelineGold
import com.example.ui.theme.VoiceCyan
import com.example.viewmodel.StudioViewModel
import java.io.File

@Composable
fun ProjectPlayerScreen(
    project: VideoProject,
    viewModel: StudioViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val playbackTelemetry by viewModel.playbackTelemetry.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val mediaRefreshToken by viewModel.mediaRefreshToken.collectAsStateWithLifecycle()
    val sceneActionMessage by viewModel.sceneActionMessage.collectAsStateWithLifecycle()
    val isSceneUpdating by viewModel.isSceneUpdating.collectAsStateWithLifecycle()

    var currentSceneIndex by remember(project.id) { mutableIntStateOf(0) }
    var isPlayingSequence by remember(project.id) { mutableStateOf(false) }
    var editingSceneIndex by remember { mutableStateOf<Int?>(null) }

    val safeIndex = currentSceneIndex.coerceIn(0, (project.scenes.size - 1).coerceAtLeast(0))
    val currentScene = project.scenes.getOrNull(safeIndex)

    BackHandler {
        viewModel.stopAudioPlayback()
        onBack()
    }

    DisposableEffect(project.id) {
        onDispose {
            viewModel.stopAudioPlayback()
        }
    }

    // Play current scene audio when sequence playback is active
    LaunchedEffect(isPlayingSequence, safeIndex, project.id, mediaRefreshToken) {
        if (isPlayingSequence && currentScene != null) {
            viewModel.playSceneAudio(project.id, safeIndex) {
                if (isPlayingSequence) {
                    if (safeIndex < project.scenes.lastIndex) {
                        currentSceneIndex = safeIndex + 1
                    } else {
                        isPlayingSequence = false
                        currentSceneIndex = 0
                    }
                }
            }
        }
    }

    CinematicBackdrop(
        modifier = modifier,
        primaryGlow = StudioCrimson,
        secondaryGlow = VoiceCyan,
        tertiaryGlow = CinemaViolet
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        viewModel.stopAudioPlayback()
                        onBack()
                    },
                    modifier = Modifier.testTag("player_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${project.parsedAspectRatio.label} · Voz ${project.voiceName} · ${project.voiceEmotion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Video Stage Viewport
            val stageAspect = if (project.parsedAspectRatio == VideoAspectRatio.LANDSCAPE_16_9) {
                16f / 9f
            } else {
                9f / 14f
            }

            val sceneProgress = if (playbackTelemetry.isPlaying && playbackTelemetry.durationMs > 0L) {
                (playbackTelemetry.positionMs.toFloat() / playbackTelemetry.durationMs.toFloat()).coerceIn(0f, 1f)
            } else 0f

            val kenBurnsScale by animateFloatAsState(
                targetValue = if (isPlayingSequence) {
                    when (currentScene?.cameraMotion) {
                        "ZOOM_OUT" -> 1.12f - 0.10f * sceneProgress
                        else -> 1.02f + 0.12f * sceneProgress
                    }
                } else 1.0f,
                animationSpec = tween(durationMillis = 320, easing = LinearEasing),
                label = "ken_burns_scale"
            )

            val voiceAmp = if (playbackTelemetry.isPlaying) playbackTelemetry.amplitude else 0f
            val avatarScale by animateFloatAsState(
                targetValue = 1f + voiceAmp * 0.08f,
                animationSpec = tween(durationMillis = 90),
                label = "avatar_lip_sync"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (project.parsedAspectRatio == VideoAspectRatio.PORTRAIT_9_16) {
                            Modifier.widthIn(max = 340.dp).align(Alignment.CenterHorizontally)
                        } else Modifier
                    )
                    .aspectRatio(stageAspect)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF06070C))
                    .border(
                        1.5.dp,
                        Brush.linearGradient(listOf(StudioCrimson.copy(alpha = 0.7f), CinemaViolet.copy(alpha = 0.55f), VoiceCyan.copy(alpha = 0.7f))),
                        RoundedCornerShape(20.dp)
                    )
            ) {
                // Scene Image
                val sceneImageFile = viewModel.getSceneImageFile(project.id, safeIndex)
                if (sceneImageFile.exists()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(sceneImageFile)
                            .setParameter("refresh", mediaRefreshToken)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Fotograma de escena ${safeIndex + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = kenBurnsScale
                                scaleY = kenBurnsScale
                            }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF151824), Color(0xFF25293E))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Escena ${safeIndex + 1} (sin imagen local)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Bottom readability scrim
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xDF0A0B10))
                            )
                        )
                )

                // Scene badge top-left
                Surface(
                    color = Color(0xB810121C),
                    shape = CircleShape,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "ESCENA ${safeIndex + 1}/${project.scenes.size.coerceAtLeast(1)} · ${currentScene?.emotion.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }

                // Talking Avatar Overlay
                val avatarLayout = project.parsedAvatarLayout
                if (avatarLayout != AvatarLayout.HIDDEN) {
                    val avatarPreset = StudioCatalog.findAvatar(
                        project.avatarId,
                        viewModel.getCustomAvatarPath(project.avatarId)
                    )
                    val avatarAlign = when (avatarLayout) {
                        AvatarLayout.HOST_FOCUS -> Alignment.Center
                        AvatarLayout.SPLIT_SCREEN -> Alignment.CenterStart
                        else -> Alignment.BottomEnd
                    }
                    val avatarSize = when (avatarLayout) {
                        AvatarLayout.HOST_FOCUS -> 132.dp
                        AvatarLayout.SPLIT_SCREEN -> 108.dp
                        else -> 82.dp
                    }
                    val avatarPad = when (avatarLayout) {
                        AvatarLayout.PIP_CORNER -> Modifier.padding(end = 14.dp, bottom = 56.dp)
                        AvatarLayout.SPLIT_SCREEN -> Modifier.padding(start = 14.dp)
                        else -> Modifier.padding(bottom = 24.dp)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(avatarAlign)
                            .then(avatarPad)
                    ) {
                        val ringColor = if (voiceAmp > 0.12f) VoiceCyan else StudioCrimson
                        Box(
                            modifier = Modifier
                                .size(avatarSize)
                                .graphicsLayer {
                                    scaleX = avatarScale
                                    scaleY = avatarScale
                                    translationY = -voiceAmp * 10f
                                }
                                .clip(CircleShape)
                                .border(
                                    width = (2.5f + voiceAmp * 3f).dp,
                                    color = ringColor,
                                    shape = CircleShape
                                )
                        ) {
                            if (avatarPreset.drawableRes != null) {
                                Image(
                                    painter = painterResource(avatarPreset.drawableRes),
                                    contentDescription = stringResource(R.string.cd_avatar_preview),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (avatarPreset.localFilePath != null) {
                                AsyncImage(
                                    model = File(avatarPreset.localFilePath),
                                    contentDescription = stringResource(R.string.cd_avatar_preview),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        if (isPlayingSequence) {
                            Spacer(modifier = Modifier.height(4.dp))
                            VoiceWaveformMeter(
                                amplitude = voiceAmp,
                                isActive = true,
                                modifier = Modifier
                                    .width(56.dp)
                                    .height(14.dp)
                            )
                        }
                    }
                }

                // Dynamic YouTube Subtitle Caption
                if (currentScene != null) {
                    Surface(
                        color = Color(0xCC0D0E16),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = currentScene.caption.ifBlank { currentScene.narration.take(80) },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Playback Transport Controls
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    LinearProgressIndicator(
                        progress = {
                            val total = project.scenes.size.coerceAtLeast(1).toFloat()
                            ((safeIndex + sceneProgress) / total).coerceIn(0f, 1f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = StudioCrimson,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatMs(playbackTelemetry.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = VoiceCyan
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (safeIndex > 0) {
                                        viewModel.stopAudioPlayback()
                                        currentSceneIndex = safeIndex - 1
                                    }
                                },
                                enabled = safeIndex > 0,
                                modifier = Modifier.testTag("player_prev_scene_button")
                            ) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = "Escena anterior")
                            }

                            Button(
                                onClick = {
                                    if (isPlayingSequence) {
                                        isPlayingSequence = false
                                        viewModel.stopAudioPlayback()
                                    } else {
                                        isPlayingSequence = true
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = StudioCrimson),
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (isPlayingSequence) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (safeIndex < project.scenes.lastIndex) {
                                        viewModel.stopAudioPlayback()
                                        currentSceneIndex = safeIndex + 1
                                    }
                                },
                                enabled = safeIndex < project.scenes.lastIndex,
                                modifier = Modifier.testTag("player_next_scene_button")
                            ) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "Escena siguiente")
                            }
                        }

                        val totalSec = project.scenes.sumOf { it.durationSec }
                        Text(
                            text = formatMs(totalSec * 1000L),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Export MP4 & Share Action Card
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { viewModel.exportProjectMp4(project) },
                            enabled = !exportState.isExporting,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoiceCyan,
                                contentColor = Color(0xFF05241F)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("export_mp4_button")
                        ) {
                            if (exportState.isExporting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF05241F)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("${(exportState.progress * 100).toInt()}%")
                            } else {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Exportar MP4", fontWeight = FontWeight.Bold)
                            }
                        }

                        val exportedFile = exportState.result?.localFile
                        if (exportedFile != null && exportedFile.exists()) {
                            OutlinedButton(
                                onClick = { shareExportedMp4(context, exportedFile, project.title) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("share_mp4_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = stringResource(R.string.cd_share_video),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Compartir")
                            }
                        }
                    }

                    AnimatedVisibility(visible = exportState.isExporting || exportState.statusText.isNotBlank()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VideoFile,
                                    contentDescription = null,
                                    tint = VoiceCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = exportState.statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (exportState.isExporting) {
                                LinearProgressIndicator(
                                    progress = { exportState.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = VoiceCyan
                                )
                            }
                        }
                    }

                    AnimatedVisibility(visible = exportState.errorMessage != null) {
                        Text(
                            text = exportState.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // Scene action status banner
            AnimatedVisibility(visible = sceneActionMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSceneUpdating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = sceneActionMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isSceneUpdating) {
                            TextButton(onClick = viewModel::clearSceneActionMessage) {
                                Text("Cerrar")
                            }
                        }
                    }
                }
            }

            // Storyboard Timeline Strip
            Text(
                text = "Línea de Tiempo (${project.scenes.size} Escenas)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                itemsIndexed(project.scenes) { idx, scene ->
                    val selected = idx == safeIndex
                    val thumbFile = viewModel.getSceneImageFile(project.id, idx)
                    Surface(
                        color = if (selected) StudioCrimson.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(168.dp)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) StudioCrimson else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                isPlayingSequence = false
                                viewModel.stopAudioPlayback()
                                currentSceneIndex = idx
                            }
                            .testTag("timeline_scene_$idx")
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                if (thumbFile.exists()) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(thumbFile)
                                            .setParameter("refresh", mediaRefreshToken)
                                            .build(),
                                        contentDescription = "Miniatura escena ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Surface(
                                    color = Color(0xBA000000),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = "${scene.durationSec}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Escena ${idx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) StudioCrimson else MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = { editingSceneIndex = idx },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("edit_scene_$idx")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Editar escena ${idx + 1}",
                                        tint = TimelineGold,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = scene.narration,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Quick Avatar Layout switcher on active video
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "Diseño de Avatar en Video",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(AvatarLayout.entries) { _, layout ->
                            FilterChip(
                                selected = project.parsedAvatarLayout == layout,
                                onClick = {
                                    viewModel.updateProjectAvatarAndLayout(project, project.avatarId, layout)
                                },
                                label = { Text(layout.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }
            }

            // YouTube SEO Kit Card
            if (project.youtubeDescription.isNotBlank() || project.youtubeTags.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kit SEO para YouTube",
                                style = MaterialTheme.typography.titleSmall,
                                color = TimelineGold
                            )
                            TextButton(
                                onClick = {
                                    val seoText = buildString {
                                        appendLine(project.title)
                                        appendLine()
                                        appendLine(project.youtubeDescription)
                                        if (project.youtubeTags.isNotEmpty()) {
                                            appendLine()
                                            append(project.youtubeTags.joinToString(" ") { "#$it" })
                                        }
                                    }
                                    copyToClipboard(context, seoText)
                                },
                                modifier = Modifier.testTag("copy_youtube_seo_button")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copiar Todo")
                            }
                        }
                        if (project.youtubeDescription.isNotBlank()) {
                            Text(
                                text = project.youtubeDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (project.youtubeTags.isNotEmpty()) {
                            Text(
                                text = project.youtubeTags.joinToString(" · ") { "#$it" },
                                style = MaterialTheme.typography.labelSmall,
                                color = VoiceCyan
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    // Scene Voice & Visual Editor Dialog
    val editIdx = editingSceneIndex
    val sceneToEdit = editIdx?.let { project.scenes.getOrNull(it) }
    if (editIdx != null && sceneToEdit != null) {
        SceneEditorDialog(
            sceneIndex = editIdx,
            scene = sceneToEdit,
            project = project,
            isUpdating = isSceneUpdating,
            onDismiss = { editingSceneIndex = null },
            onSaveVoice = { narration, caption, emotion, voice, engine, speed, pitch ->
                editingSceneIndex = null
                viewModel.updateAndResynthesizeScene(
                    project = project,
                    sceneIndex = editIdx,
                    newNarration = narration,
                    newCaption = caption,
                    newEmotion = emotion,
                    newVoiceName = voice,
                    newVoiceEngine = engine,
                    newSpeed = speed,
                    newPitch = pitch
                )
            },
            onRegenerateImage = { visualPrompt ->
                editingSceneIndex = null
                viewModel.regenerateSceneImage(project, editIdx, visualPrompt)
            }
        )
    }
}

@Composable
private fun SceneEditorDialog(
    sceneIndex: Int,
    scene: SceneItem,
    project: VideoProject,
    isUpdating: Boolean,
    onDismiss: () -> Unit,
    onSaveVoice: (String, String, String, String, VoiceEngine, Float, Float) -> Unit,
    onRegenerateImage: (String) -> Unit
) {
    var narration by remember(scene) { mutableStateOf(scene.narration) }
    var caption by remember(scene) { mutableStateOf(scene.caption) }
    var visualPrompt by remember(scene) { mutableStateOf(scene.visualPrompt) }
    var emotion by remember(scene) { mutableStateOf(scene.emotion) }
    var voiceName by remember(project) { mutableStateOf(project.voiceName) }
    var engine by remember(project) { mutableStateOf(project.parsedVoiceEngine) }
    var speed by remember(project) { mutableStateOf(project.voiceSpeed.toFloat()) }
    var pitch by remember(project) { mutableStateOf(project.voicePitch.toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Escena ${sceneIndex + 1}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = narration,
                    onValueChange = { narration = it.take(1500) },
                    label = { Text("Narración de voz") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(160) },
                    label = { Text("Subtítulo en pantalla") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Emoción de escena", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(StudioCatalog.emotions) { _, em ->
                        FilterChip(
                            selected = emotion.equals(em.id, ignoreCase = true),
                            onClick = { emotion = em.id },
                            label = { Text(em.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Voz", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    itemsIndexed(StudioCatalog.voices) { _, v ->
                        FilterChip(
                            selected = voiceName.equals(v.id, ignoreCase = true),
                            onClick = { voiceName = v.id },
                            label = { Text(v.displayName, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                Text("Velocidad: ${String.format("%.2fx", speed)}", style = MaterialTheme.typography.labelSmall)
                Slider(value = speed, onValueChange = { speed = it }, valueRange = 0.70f..1.50f)
                Text("Tono: ${String.format("%.2fx", pitch)}", style = MaterialTheme.typography.labelSmall)
                Slider(value = pitch, onValueChange = { pitch = it }, valueRange = 0.75f..1.35f)

                OutlinedTextField(
                    value = visualPrompt,
                    onValueChange = { visualPrompt = it.take(800) },
                    label = { Text("Prompt visual (para regenerar imagen)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onRegenerateImage(visualPrompt) },
                    enabled = !isUpdating && visualPrompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Regenerar Imagen IA")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveVoice(narration, caption, emotion, voiceName, engine, speed, pitch)
                },
                enabled = !isUpdating && narration.isNotBlank()
            ) {
                Text("Guardar y Regenerar Voz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

private fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format("%02d:%02d", mins, secs)
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("YouTube SEO", text))
    Toast.makeText(context, "Copiado al portapapeles", Toast.LENGTH_SHORT).show()
}

private fun shareExportedMp4(context: Context, file: File, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, title)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Compartir video a YouTube u otras apps"))
}
