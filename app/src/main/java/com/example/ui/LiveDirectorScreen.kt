package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.LiveEnergyLevel
import com.example.audio.LivePauseStyle
import com.example.model.StudioCatalog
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
import com.example.viewmodel.LiveConnectionState
import com.example.viewmodel.LiveCuePad
import com.example.viewmodel.LiveDirectorViewModel
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Interactive Cinematic Broadcast Voice Director Console powered by Gemini Live (`gemini-4-live`).
 * Provides real-time tempo/WPM control, vocal energy & pause cadence selectors,
 * hardware-styled studio Cue Pads, live line rehearsal, and direct sync back to Studio.
 */
@Composable
fun LiveDirectorScreen(
    viewModel: LiveDirectorViewModel,
    onApplyToStudio: (script: String, speed: Float, emotion: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionDeniedMessage by remember { mutableStateOf<String?>(null) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedMessage = null
            viewModel.startLiveSession()
        } else {
            permissionDeniedMessage = "Necesitamos permiso de micrófono para dirigir en vivo con Gemini Live."
        }
    }

    val isLive = uiState.connectionState == LiveConnectionState.LIVE
    val isConnecting = uiState.connectionState == LiveConnectionState.CONNECTING

    // Tempo-synced visual pulse reflecting the directed narration rhythm
    val pulseDurationMs = (950f / uiState.direction.paceMultiplier).toInt().coerceIn(420, 1400)
    val pulseTransition = rememberInfiniteTransition(label = "director_tempo_pulse")
    val tempoPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(pulseDurationMs),
            repeatMode = RepeatMode.Restart
        ),
        label = "tempo_phase"
    )
    val orbScale by pulseTransition.animateFloat(
        initialValue = 0.93f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(pulseDurationMs),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )
    val tallyAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(680),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tally_alpha"
    )

    CinematicBackdrop(
        modifier = modifier,
        primaryGlow = if (isLive) StudioCrimson else CinemaViolet,
        secondaryGlow = VoiceCyan,
        tertiaryGlow = TimelineGold,
        glowIntensity = if (isLive) 1.45f else 0.95f
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Broadcast Header + Tally ON AIR Light
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    CinemaBadge(
                        text = "CABINA EN VIVO · 48kHz",
                        accent = if (isLive) VoiceCyan else CinemaViolet,
                        showDot = true
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Director de Voz en Vivo",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Dirige el ritmo, pausas y emoción de la narración IA en tiempo real",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = if (isLive) StudioCrimson.copy(alpha = 0.24f) else CinemaVoid,
                        shape = CircleShape,
                        modifier = Modifier.border(
                            width = if (isLive) 1.5.dp else 1.dp,
                            color = if (isLive) StudioCrimson else ObsidianBorderSubtle,
                            shape = CircleShape
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .graphicsLayer { alpha = if (isLive) tallyAlpha else 0.6f }
                                    .clip(CircleShape)
                                    .background(if (isLive) StudioCrimson else MaterialTheme.colorScheme.outline)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isLive) "ON AIR" else "STANDBY",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isLive) StudioCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (uiState.transcripts.isNotEmpty()) {
                        IconButton(
                            onClick = viewModel::clearTranscripts,
                            modifier = Modifier.testTag("clear_live_transcripts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Limpiar transcripción",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 1. Live Broadcast Stage Monitor (Mic Orb + Tempo Telemetry + Voice Picker)
            CinemaGlassPanel(
                accentColor = if (isLive) VoiceCyan else StudioCrimson,
                showTopAccentBar = true,
                highlighted = isLive,
                cornerRadius = 22.dp
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Voice picker chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(StudioCatalog.voices, key = { it.id }) { voice ->
                            val selected = uiState.selectedVoice == voice.id
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectVoice(voice.id) },
                                enabled = uiState.connectionState == LiveConnectionState.IDLE,
                                label = {
                                    Text(
                                        text = "${voice.displayName} · ${voice.toneTag}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CinemaVoid.copy(alpha = 0.75f),
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = VoiceCyan.copy(alpha = 0.20f),
                                    selectedLabelColor = VoiceCyan
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = uiState.connectionState == LiveConnectionState.IDLE,
                                    selected = selected,
                                    borderColor = ObsidianBorderSubtle,
                                    selectedBorderColor = VoiceCyan
                                ),
                                modifier = Modifier.testTag("live_voice_${voice.id.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Central Console Row: Left Telemetry · Center Sonar Orb · Right Telemetry
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        TelemetryReadoutPod(
                            label = "RITMO",
                            value = String.format(Locale.US, "%.2fx", uiState.direction.paceMultiplier),
                            sublabel = "${uiState.direction.estimatedWpm} WPM",
                            accent = VoiceCyan
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(134.dp)
                        ) {
                            // Outer expanding sonar halo when LIVE
                            Box(
                                modifier = Modifier
                                    .size(132.dp)
                                    .graphicsLayer {
                                        val s = if (isLive) 0.92f + tempoPhase * 0.24f else 1f
                                        scaleX = s
                                        scaleY = s
                                        alpha = if (isLive) (1f - tempoPhase) * 0.65f else 0.18f
                                    }
                                    .clip(CircleShape)
                                    .border(
                                        1.5.dp,
                                        if (isLive) VoiceCyan else StudioCrimson,
                                        CircleShape
                                    )
                            )

                            // Ambient radial orb glow
                            Box(
                                modifier = Modifier
                                    .size(120.dp)
                                    .graphicsLayer {
                                        val s = if (isLive) orbScale else 1f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(
                                                (if (isLive) StudioCrimson else VoiceCyan).copy(alpha = 0.34f),
                                                CinemaViolet.copy(alpha = 0.14f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )

                            Button(
                                onClick = {
                                    when (uiState.connectionState) {
                                        LiveConnectionState.IDLE -> {
                                            val hasPerm = ContextCompat.checkSelfPermission(
                                                context,
                                                Manifest.permission.RECORD_AUDIO
                                            ) == PackageManager.PERMISSION_GRANTED
                                            if (hasPerm) {
                                                permissionDeniedMessage = null
                                                viewModel.startLiveSession()
                                            } else {
                                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            }
                                        }
                                        LiveConnectionState.CONNECTING,
                                        LiveConnectionState.LIVE -> viewModel.stopLiveSession()
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isLive) StudioCrimson else VoiceCyan,
                                    contentColor = if (isLive) Color.White else Color(0xFF031F1B)
                                ),
                                modifier = Modifier
                                    .size(86.dp)
                                    .border(
                                        2.5.dp,
                                        Brush.linearGradient(listOf(VoiceCyan, TimelineGold, StudioCrimson)),
                                        CircleShape
                                    )
                                    .testTag("live_director_mic_button")
                            ) {
                                if (isConnecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 3.dp,
                                        color = Color(0xFF031F1B)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isLive) Icons.Filled.CallEnd else Icons.Filled.Mic,
                                        contentDescription = stringResource(R.string.cd_live_mic),
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                        }

                        TelemetryReadoutPod(
                            label = "ENERGÍA",
                            value = uiState.direction.energy.label,
                            sublabel = uiState.direction.pauseStyle.label,
                            accent = TimelineGold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Recessed Spectrum Analyzer Monitor
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CinemaVoid.copy(alpha = 0.88f))
                            .border(
                                1.dp,
                                if (isLive) VoiceCyan.copy(alpha = 0.4f) else ObsidianBorderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        LiveRhythmMeter(
                            isLive = isLive,
                            phase = tempoPhase,
                            paceMultiplier = uiState.direction.paceMultiplier,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val feedbackText = uiState.lastCueFeedback ?: when (uiState.connectionState) {
                        LiveConnectionState.IDLE -> "Toca el micrófono para iniciar dirección de voz en tiempo real"
                        LiveConnectionState.CONNECTING -> "Conectando con cabina Gemini Live..."
                        LiveConnectionState.LIVE -> "EN VIVO · Ajusta el ritmo o pulsa una señal de estudio"
                    }
                    Text(
                        text = feedbackText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLive) VoiceCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    AnimatedVisibility(visible = permissionDeniedMessage != null || uiState.errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            Text(
                                text = permissionDeniedMessage ?: uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // 2. Real-Time Rhythm, Energy & Pause Fader Deck
            CinemaGlassPanel(
                accentColor = VoiceCyan,
                showTopAccentBar = true
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                tint = VoiceCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Control de Ritmo en Tiempo Real",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        CinemaBadge(
                            text = "${uiState.direction.paceLabel} · ${String.format(Locale.US, "%.2fx", uiState.direction.paceMultiplier)}",
                            accent = VoiceCyan
                        )
                    }

                    // Tempo Slider
                    Slider(
                        value = uiState.direction.paceMultiplier,
                        onValueChange = viewModel::updatePaceMultiplier,
                        valueRange = 0.70f..1.45f,
                        colors = SliderDefaults.colors(
                            thumbColor = VoiceCyan,
                            activeTrackColor = VoiceCyan,
                            inactiveTrackColor = ObsidianSurfaceHighest
                        ),
                        modifier = Modifier.testTag("live_pace_slider")
                    )

                    // Quick Tempo Preset Buttons
                    val presets = listOf(
                        "Lento 0.8x" to 0.80f,
                        "Natural 1.0x" to 1.00f,
                        "Ágil 1.2x" to 1.20f,
                        "Viral 1.4x" to 1.40f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { (label, value) ->
                            val active = abs(uiState.direction.paceMultiplier - value) < 0.06f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (active) VoiceCyan.copy(alpha = 0.22f)
                                        else CinemaVoid.copy(alpha = 0.75f)
                                    )
                                    .border(
                                        width = if (active) 1.5.dp else 1.dp,
                                        color = if (active) VoiceCyan else ObsidianBorderSubtle,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable { viewModel.updatePaceMultiplier(value) }
                                    .testTag("live_pace_preset_${(value * 100).toInt()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) VoiceCyan else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }

                    // Vocal Energy Level Selector
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = TimelineGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Intensidad Vocal",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LiveEnergyLevel.entries.forEach { energy ->
                            val selected = uiState.direction.energy == energy
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updateEnergyLevel(energy) },
                                label = {
                                    Text(
                                        text = energy.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CinemaVoid.copy(alpha = 0.72f),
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
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_energy_${energy.name.lowercase()}")
                            )
                        }
                    }

                    // Pause Cadence Selector
                    Text(
                        text = "Cadencia de Pausas",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LivePauseStyle.entries.forEach { pauseStyle ->
                            val selected = uiState.direction.pauseStyle == pauseStyle
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updatePauseStyle(pauseStyle) },
                                label = {
                                    Text(
                                        text = pauseStyle.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = CinemaVoid.copy(alpha = 0.72f),
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedContainerColor = StudioCrimson.copy(alpha = 0.24f),
                                    selectedLabelColor = Color.White
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorderSubtle,
                                    selectedBorderColor = StudioCrimson
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_pause_${pauseStyle.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 3. Hardware-Styled Studio Cue Pads (2x3 illuminated broadcast switcher deck)
            CinemaGlassPanel(
                accentColor = TimelineGold,
                showTopAccentBar = true
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mesa de Señales en Vivo (Cues)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        CinemaBadge(
                            text = if (isLive) "ACTIVO" else "STANDBY",
                            accent = if (isLive) VoiceCyan else TimelineGold,
                            showDot = isLive
                        )
                    }

                    val padRows = LiveCuePad.entries.chunked(3)
                    padRows.forEach { rowPads ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowPads.forEach { pad ->
                                DirectorCuePadButton(
                                    pad = pad,
                                    isTriggered = uiState.activeCuePadId == pad.id,
                                    isLive = isLive,
                                    onClick = { viewModel.triggerCuePad(pad) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 4. Live Teleprompter / Line Rehearsal Bar
            CinemaGlassPanel(
                accentColor = CinemaViolet,
                showTopAccentBar = true
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Teleprompter · Ensayar Frase en Vivo",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFD6C4FF)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = uiState.rehearsalInput,
                            onValueChange = viewModel::updateRehearsalInput,
                            placeholder = {
                                Text(
                                    "Escribe una línea para que la narre ahora...",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VoiceCyan,
                                unfocusedBorderColor = ObsidianBorderSubtle,
                                focusedContainerColor = CinemaVoid,
                                unfocusedContainerColor = CinemaVoid,
                                cursorColor = VoiceCyan
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_rehearsal_input")
                        )

                        Button(
                            onClick = viewModel::sendRehearsalLine,
                            enabled = uiState.rehearsalInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoiceCyan,
                                contentColor = Color(0xFF031F1B)
                            ),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("live_rehearsal_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayCircle,
                                contentDescription = "Narrar frase en vivo",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // 5. Live Transcript Feed
            CinemaGlassPanel(
                accentColor = StudioCrimson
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
                            text = "Monitor de Transcripción",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${uiState.transcripts.size} líneas",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (uiState.transcripts.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(CinemaVoid.copy(alpha = 0.72f))
                                .padding(horizontal = 14.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = VoiceCyan.copy(alpha = 0.75f),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Habla con tu Director IA y dirige el ritmo en tiempo real.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        uiState.transcripts.takeLast(12).forEach { msg ->
                            val align = if (msg.isUser) Alignment.End else Alignment.Start
                            val accent = when {
                                msg.isDirectorCue -> TimelineGold
                                msg.isUser -> StudioCrimson
                                else -> VoiceCyan
                            }
                            val bubbleColor = when {
                                msg.isDirectorCue -> TimelineGold.copy(alpha = 0.14f)
                                msg.isUser -> StudioCrimson.copy(alpha = 0.18f)
                                else -> CinemaVoid.copy(alpha = 0.85f)
                            }
                            Column(
                                horizontalAlignment = align,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = when {
                                        msg.isDirectorCue -> "CONSOLA DE DIRECCIÓN"
                                        msg.isUser -> "DIRECTOR"
                                        else -> "VOZ IA · ${uiState.selectedVoice.uppercase()}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                Surface(
                                    color = bubbleColor,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.border(
                                        1.dp,
                                        accent.copy(alpha = 0.35f),
                                        RoundedCornerShape(14.dp)
                                    )
                                ) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Transfer Script + Directed Pacing to Studio
            CinemaGradientActionBar(
                onClick = {
                    val script = viewModel.buildScriptFromTranscript()
                    val dir = uiState.direction
                    viewModel.stopLiveSession()
                    onApplyToStudio(script, dir.paceMultiplier, dir.energy.mappedEmotion)
                },
                enabled = true,
                gradientColors = listOf(VoiceCyan, Color(0xFF1BB8D6), CinemaViolet),
                height = 54.dp,
                cornerRadius = 16.dp,
                modifier = Modifier.testTag("send_transcript_to_script_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = Color(0xFF031F1B),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.transcripts.isNotEmpty()) {
                            "Aplicar Guión y Ritmo (${String.format(Locale.US, "%.2fx", uiState.direction.paceMultiplier)}) al Estudio"
                        } else {
                            "Aplicar Ritmo (${String.format(Locale.US, "%.2fx", uiState.direction.paceMultiplier)}) al Estudio"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF031F1B),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun TelemetryReadoutPod(
    label: String,
    value: String,
    sublabel: String,
    accent: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(92.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CinemaVoid.copy(alpha = 0.75f))
            .border(1.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = accent,
            maxLines = 1
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun DirectorCuePadButton(
    pad: LiveCuePad,
    isTriggered: Boolean,
    isLive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (pad) {
        LiveCuePad.FASTER -> VoiceCyan
        LiveCuePad.SLOWER -> TimelineGold
        LiveCuePad.DRAMATIC_PAUSE -> StudioCrimson
        LiveCuePad.MORE_EMOTION -> Color(0xFFFF4D8D)
        LiveCuePad.REPEAT_TAKE -> CinemaViolet
        LiveCuePad.VIRAL_HOOK -> VoiceCyan
    }
    val icon: ImageVector = when (pad) {
        LiveCuePad.FASTER -> Icons.Filled.FastForward
        LiveCuePad.SLOWER -> Icons.Filled.SlowMotionVideo
        LiveCuePad.DRAMATIC_PAUSE -> Icons.Filled.PauseCircle
        LiveCuePad.MORE_EMOTION -> Icons.Filled.Whatshot
        LiveCuePad.REPEAT_TAKE -> Icons.Filled.Replay
        LiveCuePad.VIRAL_HOOK -> Icons.Filled.Bolt
    }
    val bgColor by animateColorAsState(
        targetValue = when {
            isTriggered -> accent.copy(alpha = 0.34f)
            isLive -> ObsidianSurfaceHigh
            else -> CinemaVoid.copy(alpha = 0.85f)
        },
        label = "cue_pad_bg"
    )

    Box(
        modifier = modifier
            .height(78.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgColor)
            .border(
                width = if (isTriggered) 1.5.dp else 1.dp,
                color = if (isTriggered) accent else accent.copy(alpha = if (isLive) 0.38f else 0.20f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag("live_cue_pad_${pad.id}")
    ) {
        // Hardware LED accent bar along the top edge of the pad
        Box(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(3.dp)
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(bottomStart = 4.dp, bottomEnd = 4.dp))
                .background(
                    accent.copy(alpha = if (isTriggered) 1f else if (isLive) 0.72f else 0.32f)
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isTriggered || isLive) accent else accent.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = pad.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = pad.shortBadge,
                style = MaterialTheme.typography.labelSmall,
                color = accent.copy(alpha = if (isLive || isTriggered) 0.98f else 0.65f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LiveRhythmMeter(
    isLive: Boolean,
    phase: Float,
    paceMultiplier: Float,
    modifier: Modifier = Modifier
) {
    val activeColor = VoiceCyan
    val goldColor = TimelineGold
    val crimsonColor = StudioCrimson
    val idleColor = ObsidianBorderSubtle
    Canvas(modifier = modifier) {
        val barCount = 26
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)

        for (i in 0 until barCount) {
            val norm = i.toFloat() / (barCount - 1).toFloat()
            val wave = if (isLive) {
                val angle = (norm * 2.6f + phase * 2f) * PI
                val envelope = 0.25f + 0.75f * sin(norm * PI).toFloat()
                (0.20f + 0.78f * abs(sin(angle)).toFloat() * envelope * (0.72f + 0.25f * paceMultiplier))
                    .coerceIn(0.14f, 1f)
            } else {
                0.18f + 0.16f * sin(norm * PI).toFloat()
            }
            val h = size.height * wave
            val x = i * (barWidth + gap)
            val y = (size.height - h) / 2f
            val color = when {
                !isLive -> idleColor.copy(alpha = 0.75f)
                wave > 0.80f -> crimsonColor
                wave > 0.64f -> goldColor
                else -> activeColor
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}
