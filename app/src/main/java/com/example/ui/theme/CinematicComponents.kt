package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Full-screen cinematic obsidian canvas with subtle atmospheric anamorphic light blooms
 * that establish broadcast-studio depth without compromising legibility.
 */
@Composable
fun CinematicBackdrop(
    modifier: Modifier = Modifier,
    primaryGlow: Color = StudioCrimson,
    secondaryGlow: Color = VoiceCyan,
    tertiaryGlow: Color = CinemaViolet,
    glowIntensity: Float = 1f,
    contentAlignment: Alignment = Alignment.TopCenter,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CinemaVoid,
                        ObsidianBg,
                        Color(0xFF080A12)
                    )
                )
            )
            .drawBehind {
                val intensity = glowIntensity.coerceIn(0.4f, 1.8f)
                // Top-left cinema key light
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryGlow.copy(alpha = 0.16f * intensity),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.08f),
                        radius = size.width * 0.85f
                    ),
                    center = Offset(size.width * 0.12f, size.height * 0.08f),
                    radius = size.width * 0.85f
                )
                // Mid-right broadcast rim light
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryGlow.copy(alpha = 0.12f * intensity),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.36f),
                        radius = size.width * 0.72f
                    ),
                    center = Offset(size.width * 0.92f, size.height * 0.36f),
                    radius = size.width * 0.72f
                )
                // Subtle lower ultraviolet fill
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            tertiaryGlow.copy(alpha = 0.09f * intensity),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.30f, size.height * 0.85f),
                        radius = size.width * 0.75f
                    ),
                    center = Offset(size.width * 0.30f, size.height * 0.85f),
                    radius = size.width * 0.75f
                )
            },
        contentAlignment = contentAlignment,
        content = content
    )
}

/**
 * Signature layered cinema post-production panel with vertical obsidian glass gradient,
 * luminous hairline border, and optional top anamorphic accent strip.
 */
@Composable
fun CinemaGlassPanel(
    modifier: Modifier = Modifier,
    accentColor: Color = ObsidianBorder,
    showTopAccentBar: Boolean = false,
    highlighted: Boolean = false,
    cornerRadius: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val borderBrush = if (highlighted) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.85f),
                CinemaViolet.copy(alpha = 0.55f),
                accentColor.copy(alpha = 0.35f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.32f),
                ObsidianBorderSubtle.copy(alpha = 0.85f)
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianSurfaceHigh.copy(alpha = 0.92f),
                        ObsidianSurface.copy(alpha = 0.96f)
                    )
                )
            )
            .border(
                width = if (highlighted) 1.5.dp else 1.dp,
                brush = borderBrush,
                shape = shape
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (showTopAccentBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    accentColor.copy(alpha = 0.9f),
                                    accentColor.copy(alpha = 0.35f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            content()
        }
    }
}

/**
 * Monospace cinema badge for technical readouts (e.g., REC 24FPS, 48kHz, ESCENAS, STUDIO PRO).
 */
@Composable
fun CinemaBadge(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = false
) {
    Surface(
        color = accent.copy(alpha = 0.14f),
        shape = CircleShape,
        modifier = modifier.border(1.dp, accent.copy(alpha = 0.42f), CircleShape)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

/**
 * Vibrant cinema gradient CTA button with full-width luminous finish and ripple feedback.
 */
@Composable
fun CinemaGradientActionBar(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    gradientColors: List<Color> = listOf(StudioCrimson, Color(0xFFD9267A), CinemaViolet),
    height: Dp = 58.dp,
    cornerRadius: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val brush = if (enabled) {
        Brush.horizontalGradient(gradientColors)
    } else {
        Brush.horizontalGradient(
            listOf(
                ObsidianSurfaceHighest,
                ObsidianSurfaceHigh
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(brush)
            .border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (enabled) 0.32f else 0.08f),
                        Color.Transparent
                    )
                ),
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}
