package com.zamantv.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zamantv.tv.ui.theme.Amber
import com.zamantv.tv.ui.theme.Cream
import com.zamantv.tv.ui.theme.Ink
import com.zamantv.tv.ui.theme.Muted

/** Parses a catalogue colour like "#F2A03B", falling back to the theme amber. */
fun String.toComposeColor(fallback: Color = Amber): Color =
    runCatching { Color(android.graphics.Color.parseColor(this)) }.getOrDefault(fallback)

/** Subtle CRT treatment: scanlines plus a soft vignette. Purely decorative. */
@Composable
fun CrtOverlay(modifier: Modifier = Modifier, enabled: Boolean = true) {
    if (!enabled) return
    Canvas(modifier.fillMaxSize()) {
        val line = 1.2.dp.toPx()
        val gap = 3.4.dp.toPx()
        var y = 0f
        while (y < size.height) {
            drawRect(
                color = Color.Black.copy(alpha = 0.16f),
                topLeft = Offset(0f, y),
                size = Size(size.width, line)
            )
            y += gap
        }
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)),
                center = Offset(size.width / 2f, size.height / 2f),
                radius = size.maxDimension * 0.72f
            )
        )
    }
}

/** Background of the whole app: warm glow behind a dark wood-and-plastic room. */
@Composable
fun RoomBackdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF0E1118), Color(0xFF08090D), Color(0xFF04050A))
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Amber.copy(alpha = 0.12f), Color.Transparent),
                center = Offset(size.width * 0.62f, size.height * 0.34f),
                radius = size.maxDimension * 0.55f
            )
        )
    }
}

/**
 * A television-remote friendly button: large hit area, unmistakable focus ring.
 *
 * Compose's `clickable` already handles DPAD_CENTER / Enter on Android TV, so
 * every control in the app is reachable and activatable with a standard remote.
 */
@Composable
fun FocusButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
    accent: Color = Amber,
    selected: Boolean = false,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "focus-scale")
    val glow by animateFloatAsState(if (focused || selected) 1f else 0f, label = "focus-glow")

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                if (focused) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.045f)
            )
            .border(
                width = if (focused) 2.5.dp else 1.dp,
                color = when {
                    focused -> accent
                    selected -> accent.copy(alpha = 0.55f)
                    else -> Color.White.copy(alpha = 0.10f)
                },
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // A faint amber bloom marks the focused control across a living room.
        if (glow > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.radialGradient(
                            listOf(accent.copy(alpha = 0.10f * glow), Color.Transparent)
                        )
                    )
            )
        }
        content()
    }
}

/** Small uppercase label used across the chrome. */
@Composable
fun MicroLabel(text: String, color: Color = Muted, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        color = color,
        fontSize = 10.sp,
        letterSpacing = 2.sp,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

/** Retro channel emblem drawn natively: no image assets, crisp at 4K. */
@Composable
fun ChannelEmblem(
    logoText: String,
    accent: Color,
    modifier: Modifier = Modifier,
    size: Int = 64,
    dimmed: Boolean = false
) {
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 5).dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = if (dimmed) 0.18f else 0.34f),
                        Ink.copy(alpha = 0.9f)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = if (dimmed) 0.25f else 0.7f), RoundedCornerShape((size / 5).dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = logoText,
            color = if (dimmed) Cream.copy(alpha = 0.5f) else Cream,
            fontSize = (size / 3.1).sp,
            letterSpacing = 1.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Black
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 6.dp)
                .size(width = (size / 2.4).dp, height = 2.dp)
                .background(accent.copy(alpha = 0.85f))
        )
    }
}
