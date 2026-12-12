package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AvatarLayout
import com.example.model.AvatarPreset
import com.example.model.StudioCatalog
import com.example.model.VideoAspectRatio
import com.example.ui.theme.CinemaBadge
import com.example.ui.theme.CinemaGlassPanel
import com.example.ui.theme.CinemaGradientActionBar
import com.example.ui.theme.CinemaViolet
import com.example.ui.theme.CinemaVoid
import com.example.ui.theme.CinematicBackdrop
import com.example.ui.theme.ObsidianBorderSubtle
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.TimelineGold
import com.example.ui.theme.VoiceCyan
import com.example.viewmodel.StudioViewModel
import java.io.File
import java.util.Locale

@Composable
fun StudioCreateScreen(
    viewModel: StudioViewModel,
    onOpenProject: (String) -> Unit,
    onOpenLiveDirector: () -> Unit,
    modifier: Modifier = Modifier
) {
    val draft by viewModel.draft.collectAsStateWithLifecycle()
    val generation by viewModel.generation.collectAsStateWithLifecycle()
    val voicePreview by viewModel.voicePreview.collectAsStateWithLifecycle()
    val playbackTelemetry by viewModel.playbackTelemetry.collectAsStateWithLifecycle()
    val customAvatars by viewModel.customAvatars.collectAsStateWithLifecycle()
    val customAvatarState by viewModel.customAvatarState.collectAsStateWithLifecycle()

    var showCreateAvatarDialog by remember { mutableStateOf(false) }

    CinematicBackdrop(
        modifier = modifier,
        primaryGlow = StudioCrimson,
        secondaryGlow = VoiceCyan,
        tertiaryGlow = CinemaViolet
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Studio Header Banner
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    CinemaBadge(
                        text = "ESTUDIO PRO · IA 4K",
                        accent = TimelineGold,
                        showDot = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Estudio CineGuion",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Edita tu guión y produce videos cinematográficos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    VoiceCyan.copy(alpha = 0.18f),
                                    CinemaViolet.copy(alpha = 0.22f)
                                )
                            )
                        )
                        .border(
                            1.dp,
                            Brush.horizontalGradient(listOf(VoiceCyan, CinemaViolet)),
                            CircleShape
                        )
                        .clickable(onClick = onOpenLiveDirector)
                        .testTag("studio_live_director_shortcut")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(VoiceCyan)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Director Live",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = VoiceCyan
                        )
                    }
                }
            }

            // 1. Cinema Screenplay Editor Card + Starter Templates
            val wordCount = draft.script.trim().split(Regex("\\s+")).count { it.isNotBlank() }
            val estSeconds = if (wordCount == 0) 0 else ((wordCount / (2.35 * draft.voiceSpeed)).toInt()).coerceAtLeast(8)
            val estScenes = if (wordCount == 0) 0 else (wordCount / 28 + 1).coerceIn(2, 10)
            val timecodeText = String.format(Locale.US, "%02d:%02d", estSeconds / 60, estSeconds % 60)

            CinemaGlassPanel(
                accentColor = StudioCrimson,
                showTopAccentBar = true
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(StudioCrimson.copy(alpha = 0.18f))
                                    .border(1.dp, StudioCrimson.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MovieCreation,
                                    contentDescription = null,
                                    tint = StudioCrimson,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Mesa de Guión",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Teleprompter & corte automático por escenas",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CinemaBadge(
                                text = timecodeText,
                                accent = if (wordCount > 0) VoiceCyan else TimelineGold
                            )
                            if (draft.script.isNotBlank()) {
                                IconButton(
                                    onClick = { viewModel.updateScript("") },
                                    modifier = Modifier.testTag("clear_script_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = "Limpiar guión",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Quick starter cinema templates
                    val templateAccents = listOf(StudioCrimson, VoiceCyan, TimelineGold, CinemaViolet)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(vertical = 10.dp)
                    ) {
                        itemsIndexed(StudioCatalog.scriptTemplates, key = { _, it -> it.id }) { idx, tpl ->
                            val chipAccent = templateAccents[idx % templateAccents.size]
                            Surface(
                                color = ObsidianSurfaceHighest.copy(alpha = 0.85f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .border(1.dp, chipAccent.copy(alpha = 0.35f), CircleShape)
                                    .clip(CircleShape)
                                    .clickable { viewModel.applyTemplate(tpl.id) }
                                    .testTag("template_${tpl.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(chipAccent)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tpl.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = chipAccent
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tpl.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    // Recessed cinema ink editor
                    OutlinedTextField(
                        value = draft.script,
                        onValueChange = viewModel::updateScript,
                        placeholder = {
                            Text(
                                "Escribe o pega aquí el guión completo de tu video de YouTube...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                            )
                        },
                        minLines = 5,
                        maxLines = 10,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = StudioCrimson,
                            unfocusedBorderColor = ObsidianBorderSubtle,
                            focusedContainerColor = CinemaVoid,
                            unfocusedContainerColor = CinemaVoid,
                            cursorColor = VoiceCyan
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("script_input_field")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Script Telemetry Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(CinemaVoid.copy(alpha = 0.75f))
                            .border(1.dp, ObsidianBorderSubtle, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$wordCount PALABRAS",
                                style = MaterialTheme.typography.labelSmall,
                                color = VoiceCyan
                            )
                            Text(
                                text = "~$estScenes ESCENAS",
                                style = MaterialTheme.typography.labelSmall,
                                color = TimelineGold
                            )
                        }
                        Text(
                            text = "${draft.script.length}/10000",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. Format & Visual Style Card
            CinemaGlassPanel(
                accentColor = TimelineGold,
                showTopAccentBar = true
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TimelineGold.copy(alpha = 0.16f))
                                .border(1.dp, TimelineGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SmartDisplay,
                                contentDescription = null,
                                tint = TimelineGold,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Formato y Dirección de Arte",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Encuadre de cámara y paleta visual IA",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VideoAspectRatio.entries.forEach { ratio ->
                            val selected = draft.aspectRatio == ratio
                            val cardBg = if (selected) {
                                Brush.linearGradient(
                                    listOf(
                                        StudioCrimson.copy(alpha = 0.24f),
                                        CinemaViolet.copy(alpha = 0.16f)
                                    )
                                )
                            } else {
                                Brush.linearGradient(
                                    listOf(CinemaVoid.copy(alpha = 0.72f), ObsidianSurfaceHigh)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(cardBg)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) StudioCrimson else ObsidianBorderSubtle,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { viewModel.updateAspectRatio(ratio) }
                                    .testTag("aspect_${ratio.name.lowercase()}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Mini aspect ratio frame preview
                                    val frameW = if (ratio == VideoAspectRatio.LANDSCAPE_16_9) 24.dp else 15.dp
                                    val frameH = if (ratio == VideoAspectRatio.LANDSCAPE_16_9) 15.dp else 24.dp
                                    Box(
                                        modifier = Modifier
                                            .size(width = frameW, height = frameH)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(
                                                if (selected) StudioCrimson.copy(alpha = 0.3f)
                                                else ObsidianSurfaceHighest
                                            )
                                            .border(
                                                1.5.dp,
                                                if (selected) StudioCrimson else MaterialTheme.colorScheme.outline,
                                                RoundedCornerShape(4.dp)
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = ratio.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = ratio.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (selected) TimelineGold else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(StudioCatalog.visualStyles) { style ->
                            val selected = draft.visualStyle == style
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updateVisualStyle(style) },
                                label = { Text(style, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CinemaVoid.copy(alpha = 0.7f),
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = TimelineGold.copy(alpha = 0.22f),
                                    selectedLabelColor = TimelineGold
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorderSubtle,
                                    selectedBorderColor = TimelineGold
                                ),
                                modifier = Modifier.testTag("style_chip_${style.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 3. Avatar Presenter Card
            CinemaGlassPanel(
                accentColor = CinemaViolet,
                showTopAccentBar = true
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(CinemaViolet.copy(alpha = 0.20f))
                                    .border(1.dp, CinemaViolet.copy(alpha = 0.50f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonPin,
                                    contentDescription = null,
                                    tint = CinemaViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Avatar Presentador",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Surface(
                            color = CinemaViolet.copy(alpha = 0.16f),
                            shape = CircleShape,
                            modifier = Modifier
                                .border(1.dp, CinemaViolet.copy(alpha = 0.5f), CircleShape)
                                .clip(CircleShape)
                                .clickable {
                                    viewModel.clearCustomAvatarError()
                                    showCreateAvatarDialog = true
                                }
                                .testTag("create_custom_avatar_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = Color(0xFFD6C4FF),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Crear IA",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFD6C4FF)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val allAvatars = StudioCatalog.presetAvatars + customAvatars
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 4.dp)
                    ) {
                        items(allAvatars, key = { it.id }) { avatar ->
                            AvatarChoiceCard(
                                avatar = avatar,
                                selected = draft.avatarId == avatar.id,
                                onClick = { viewModel.updateAvatar(avatar.id) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Encuadre del Presentador",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AvatarLayout.entries) { layout ->
                            val selected = draft.avatarLayout == layout
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updateAvatarLayout(layout) },
                                label = { Text(layout.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CinemaVoid.copy(alpha = 0.7f),
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = CinemaViolet.copy(alpha = 0.25f),
                                    selectedLabelColor = Color.White
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorderSubtle,
                                    selectedBorderColor = CinemaViolet
                                ),
                                modifier = Modifier.testTag("avatar_layout_${layout.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 4. Advanced Multi-Voice TTS & Emotion Studio Panel
            VoiceStudioPanel(
                selectedEngine = draft.voiceEngine,
                selectedVoiceName = draft.voiceName,
                selectedEmotion = draft.voiceEmotion,
                speed = draft.voiceSpeed,
                pitch = draft.voicePitch,
                isPreviewSynthesizing = voicePreview.isSynthesizing,
                previewError = voicePreview.errorMessage,
                playbackTelemetry = playbackTelemetry,
                onEngineChange = viewModel::updateVoiceEngine,
                onVoiceChange = viewModel::updateVoiceName,
                onEmotionChange = viewModel::updateVoiceEmotion,
                onSpeedChange = viewModel::updateVoiceSpeed,
                onPitchChange = viewModel::updateVoicePitch,
                onPreviewClick = viewModel::previewCurrentVoice,
                onStopPreviewClick = viewModel::stopAudioPlayback
            )

            // 5. Generation Progress / Error Card + Primary Cinema CTA
            AnimatedVisibility(visible = generation.errorMessage != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = generation.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::clearGenerationError) {
                            Text("OK")
                        }
                    }
                }
            }

            AnimatedVisibility(visible = generation.isGenerating) {
                CinemaGlassPanel(
                    accentColor = VoiceCyan,
                    highlighted = true,
                    cornerRadius = 18.dp
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = generation.stepLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            CinemaBadge(
                                text = "${(generation.progress * 100).toInt()}%",
                                accent = VoiceCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = generation.detailLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { generation.progress.coerceIn(0.02f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = StudioCrimson,
                            trackColor = CinemaVoid
                        )
                    }
                }
            }

            CinemaGradientActionBar(
                onClick = { viewModel.generateVideoFromDraft(onProjectReady = onOpenProject) },
                enabled = !generation.isGenerating,
                gradientColors = listOf(StudioCrimson, Color(0xFFE02878), CinemaViolet),
                modifier = Modifier.testTag("generate_video_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (generation.isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Produciendo Video Cinematográfico...",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Generar Video Automáticamente",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showCreateAvatarDialog) {
        CreateCustomAvatarDialog(
            isGenerating = customAvatarState.isGenerating,
            errorMessage = customAvatarState.errorMessage,
            onDismiss = {
                if (!customAvatarState.isGenerating) showCreateAvatarDialog = false
            },
            onGenerate = { desc ->
                viewModel.generateCustomAvatar(desc) {
                    showCreateAvatarDialog = false
                }
            }
        )
    }
}

@Composable
private fun AvatarChoiceCard(
    avatar: AvatarPreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) CinemaViolet.copy(alpha = 0.14f) else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("avatar_card_${avatar.id}")
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            val ringBrush = if (selected) {
                Brush.linearGradient(listOf(StudioCrimson, TimelineGold, VoiceCyan))
            } else {
                Brush.linearGradient(listOf(ObsidianBorderSubtle, ObsidianBorderSubtle))
            }
            val imgModifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .border(if (selected) 2.5.dp else 1.dp, ringBrush, CircleShape)

            if (avatar.drawableRes != null) {
                Image(
                    painter = painterResource(avatar.drawableRes),
                    contentDescription = stringResource(R.string.cd_avatar_preview),
                    contentScale = ContentScale.Crop,
                    modifier = imgModifier
                )
            } else if (avatar.localFilePath != null) {
                AsyncImage(
                    model = File(avatar.localFilePath),
                    contentDescription = stringResource(R.string.cd_avatar_preview),
                    contentScale = ContentScale.Crop,
                    modifier = imgModifier
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = VoiceCyan,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(CinemaVoid)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = avatar.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Text(
            text = avatar.role,
            style = MaterialTheme.typography.bodySmall,
            color = if (selected) VoiceCyan else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun CreateCustomAvatarDialog(
    isGenerating: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onGenerate: (String) -> Unit
) {
    var description by remember {
        mutableStateOf("Joven presentador tech estilo 3D con gafas modernas, chaqueta oscura y luces neón azul")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurfaceHigh,
        title = {
            Text(
                text = "Crear Avatar Presentador IA",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Describe la apariencia y estilo de tu presentador virtual. Gemini generará un retrato 3D de estudio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(300) },
                    label = { Text("Descripción del avatar") },
                    minLines = 3,
                    maxLines = 5,
                    enabled = !isGenerating,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaViolet,
                        unfocusedBorderColor = ObsidianBorderSubtle,
                        focusedContainerColor = CinemaVoid,
                        unfocusedContainerColor = CinemaVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_avatar_prompt_input")
                )
                if (isGenerating) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = VoiceCyan
                        )
                        Text(
                            text = "Generando avatar con IA (puede tomar 20-45s)...",
                            style = MaterialTheme.typography.bodySmall,
                            color = VoiceCyan
                        )
                    }
                }
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onGenerate(description) },
                enabled = !isGenerating && description.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = StudioCrimson),
                modifier = Modifier.testTag("confirm_generate_avatar_button")
            ) {
                Text(if (isGenerating) "Creando..." else "Generar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isGenerating) {
                Text("Cancelar")
            }
        }
    )
}
