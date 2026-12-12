package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.PlaybackTelemetry
import com.example.model.StudioCatalog
import com.example.model.VoiceEngine
import com.example.model.VoiceProfile
import com.example.ui.theme.CinemaBadge
import com.example.ui.theme.CinemaGlassPanel
import com.example.ui.theme.CinemaViolet
import com.example.ui.theme.CinemaVoid
import com.example.ui.theme.ObsidianBorderSubtle
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.ObsidianSurfaceHighest
import com.example.ui.theme.StudioCrimson
import com.example.ui.theme.TimelineGold
import com.example.ui.theme.VoiceCyan
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Advanced Multi-Voice TTS Broadcast Rack:
 * Engine toggle (Gemini AI HD / Device TTS), 8 studio voices,
 * emotion chips, independent speed & pitch faders, and live VU-style waveform preview.
 */
@Composable
fun VoiceStudioPanel(
    selectedEngine: VoiceEngine,
    selectedVoiceName: String,
    selectedEmotion: String,
    speed: Float,
    pitch: Float,
    isPreviewSynthesizing: Boolean,
    previewError: String?,
    playbackTelemetry: PlaybackTelemetry,
    onEngineChange: (VoiceEngine) -> Unit,
    onVoiceChange: (String) -> Unit,
    onEmotionChange: (String) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onPreviewClick: () -> Unit,
    onStopPreviewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    CinemaGlassPanel(
        accentColor = VoiceCyan,
        showTopAccentBar = true,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VoiceCyan.copy(alpha = 0.16f))
                            .border(1.dp, VoiceCyan.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = null,
                            tint = VoiceCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Motor de Voz Avanzado",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Voces, emoción, tono y velocidad",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                CinemaBadge(
                    text = "DSP 48kHz",
                    accent = VoiceCyan
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Voice Engine Selector (Gemini HD vs Local Device TTS)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceEngine.entries.forEach { engine ->
                    val active = engine == selectedEngine
                    val bg = if (active) {
                        Brush.linearGradient(
                            listOf(
                                VoiceCyan.copy(alpha = 0.22f),
                                CinemaViolet.copy(alpha = 0.12f)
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
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .border(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) VoiceCyan else ObsidianBorderSubtle,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onEngineChange(engine) }
                            .testTag("voice_engine_${engine.name.lowercase()}")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(
                                text = engine.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) VoiceCyan else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = engine.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 8 Studio Voices Carousel
            Text(
                text = "Voz del Narrador",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(StudioCatalog.voices, key = { it.id }) { voice ->
                    VoiceProfileCard(
                        voice = voice,
                        selected = voice.id.equals(selectedVoiceName, ignoreCase = true),
                        onClick = { onVoiceChange(voice.id) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Emotion / Style Selector
            Text(
                text = "Emoción y Estilo de Narración",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StudioCatalog.emotions, key = { it.id }) { emotion ->
                    val selected = emotion.id.equals(selectedEmotion, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onEmotionChange(emotion.id) },
                        label = {
                            Text(
                                text = emotion.label,
                                style = MaterialTheme.typography.labelMedium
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
                        modifier = Modifier.testTag("emotion_chip_${emotion.id.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Speed Slider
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
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Velocidad",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                CinemaBadge(
                    text = String.format(Locale.US, "%.2fx", speed),
                    accent = VoiceCyan
                )
            }
            Slider(
                value = speed,
                onValueChange = onSpeedChange,
                valueRange = 0.70f..1.50f,
                colors = SliderDefaults.colors(
                    thumbColor = VoiceCyan,
                    activeTrackColor = VoiceCyan,
                    inactiveTrackColor = ObsidianSurfaceHighest
                ),
                modifier = Modifier.testTag("voice_speed_slider")
            )

            // Pitch (Tono) Slider
            val semitones = (12.0 * ln(pitch.toDouble().coerceAtLeast(0.5)) / ln(2.0)).roundToInt()
            val pitchLabel = when {
                semitones > 0 -> "+$semitones st · Agudo"
                semitones < 0 -> "$semitones st · Grave"
                else -> "0 st · Natural"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Tune,
                        contentDescription = null,
                        tint = TimelineGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Tono (Pitch)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                CinemaBadge(
                    text = pitchLabel,
                    accent = TimelineGold
                )
            }
            Slider(
                value = pitch,
                onValueChange = onPitchChange,
                valueRange = 0.75f..1.35f,
                colors = SliderDefaults.colors(
                    thumbColor = TimelineGold,
                    activeTrackColor = TimelineGold,
                    inactiveTrackColor = ObsidianSurfaceHighest
                ),
                modifier = Modifier.testTag("voice_pitch_slider")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Recessed Broadcast Voice Preview Monitor + Live Equalizer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CinemaVoid.copy(alpha = 0.85f))
                    .border(
                        1.dp,
                        if (playbackTelemetry.isPlaying) VoiceCyan.copy(alpha = 0.6f) else ObsidianBorderSubtle,
                        RoundedCornerShape(14.dp)
                    )
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        if (playbackTelemetry.isPlaying) onStopPreviewClick() else onPreviewClick()
                    },
                    enabled = !isPreviewSynthesizing,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (playbackTelemetry.isPlaying) StudioCrimson else VoiceCyan,
                        contentColor = if (playbackTelemetry.isPlaying) Color.White else Color(0xFF031F1B)
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("preview_voice_button")
                ) {
                    if (isPreviewSynthesizing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF031F1B)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sintetizando...", style = MaterialTheme.typography.labelLarge)
                    } else {
                        Icon(
                            imageVector = if (playbackTelemetry.isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (playbackTelemetry.isPlaying) "Detener" else "Probar Voz",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                VoiceWaveformMeter(
                    amplitude = if (playbackTelemetry.isPlaying) playbackTelemetry.amplitude else 0.08f,
                    isActive = playbackTelemetry.isPlaying,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                )
            }

            AnimatedVisibility(visible = previewError != null) {
                Text(
                    text = previewError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun VoiceProfileCard(
    voice: VoiceProfile,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgBrush = if (selected) {
        Brush.verticalGradient(
            listOf(
                StudioCrimson.copy(alpha = 0.24f),
                CinemaViolet.copy(alpha = 0.16f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(ObsidianSurfaceHigh, CinemaVoid.copy(alpha = 0.85f))
        )
    }

    Box(
        modifier = Modifier
            .width(140.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bgBrush)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                brush = if (selected) {
                    Brush.linearGradient(listOf(StudioCrimson, TimelineGold))
                } else {
                    Brush.linearGradient(listOf(ObsidianBorderSubtle, ObsidianBorderSubtle))
                },
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag("voice_card_${voice.id.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = voice.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = if (selected) StudioCrimson else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = voice.role,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) StudioCrimson.copy(alpha = 0.30f)
                        else CinemaVoid.copy(alpha = 0.7f)
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = voice.toneTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) TimelineGold else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun VoiceWaveformMeter(
    amplitude: Float,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val activeCyan = VoiceCyan
    val peakGold = TimelineGold
    val peakCrimson = StudioCrimson
    val inactiveColor = ObsidianBorderSubtle

    Canvas(modifier = modifier) {
        val barCount = 18
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3f)
        val center = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val dist = abs(i - center) / center
            val shapeWeight = 1f - dist * 0.52f
            val dynamic = if (isActive) {
                (0.18f + amplitude * 0.88f * shapeWeight).coerceIn(0.16f, 1f)
            } else {
                0.16f + 0.14f * shapeWeight
            }
            val h = size.height * dynamic
            val x = i * (barWidth + gap)
            val y = (size.height - h) / 2f
            val color = when {
                !isActive -> inactiveColor.copy(alpha = 0.75f)
                dynamic > 0.80f -> peakCrimson
                dynamic > 0.62f -> peakGold
                else -> activeCyan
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
