package com.zamantv.tv.ui

import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.zamantv.tv.R
import com.zamantv.tv.data.Channel
import com.zamantv.tv.player.PlayerState
import com.zamantv.tv.ui.theme.Amber
import com.zamantv.tv.ui.theme.Cream
import com.zamantv.tv.ui.theme.DeepInk
import com.zamantv.tv.ui.theme.Ink
import com.zamantv.tv.ui.theme.Muted
import com.zamantv.tv.ui.theme.Panel
import com.zamantv.tv.ui.theme.SignalRed
import com.zamantv.tv.ui.theme.Teal
import kotlinx.coroutines.delay

@Composable
fun ChannelRail(
    channels: List<Channel>,
    currentId: String?,
    favorites: Set<String>,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(channels.size) {
        if (channels.isNotEmpty()) {
            delay(250)
            runCatching { firstFocus.requestFocus() }
        }
    }

    Column(modifier.fillMaxHeight()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(width = 14.dp, height = 3.dp).background(Amber))
            Spacer(Modifier.width(8.dp))
            Text("CHANNEL STRIP", color = Amber, fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.weight(1f))
            Text("${channels.size} STATIONS", color = Muted, fontSize = 10.sp, letterSpacing = 1.sp)
        }

        LazyColumn(
            modifier = Modifier.fillMaxHeight(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 16.dp, end = 12.dp, bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(channels, key = { _, item -> item.id }) { index, channel ->
                RailItem(
                    number = index + 1,
                    channel = channel,
                    selected = channel.id == currentId,
                    favorite = favorites.contains(channel.id),
                    modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    onClick = { onSelect(channel.id) }
                )
            }
        }
    }
}

@Composable
private fun RailItem(
    number: Int,
    channel: Channel,
    selected: Boolean,
    favorite: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val accent = channel.accent.toComposeColor()
    FocusButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        accent = accent,
        selected = selected
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = number.toString().padStart(2, '0'),
                color = if (selected) accent else Muted,
                fontSize = 12.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.width(26.dp)
            )
            ChannelEmblem(
                logoText = channel.logoText,
                accent = accent,
                size = 44,
                dimmed = !channel.isAvailable
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        channel.name,
                        color = Cream,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (favorite) {
                        Spacer(Modifier.width(5.dp))
                        Icon(Icons.Rounded.Star, null, tint = Amber, modifier = Modifier.size(12.dp))
                    }
                }
                Text(
                    text = if (channel.isAvailable) channel.category.uppercase()
                    else "SOURCE NOT SET",
                    color = if (channel.isAvailable) Muted else SignalRed.copy(alpha = 0.85f),
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp,
                    maxLines = 1
                )
            }
            if (selected) {
                Box(
                    Modifier
                        .size(width = 3.dp, height = 26.dp)
                        .background(accent, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
fun PlayerStage(
    modifier: Modifier,
    channel: Channel?,
    player: ExoPlayer,
    playerState: PlayerState,
    powerOn: Boolean,
    fullscreen: Boolean,
    crtEffects: Boolean,
    channelNumber: Int,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onTogglePower: () -> Unit
) {
    val accent = channel?.accent?.toComposeColor() ?: Amber
    val shape = RoundedCornerShape(if (fullscreen) 0.dp else 20.dp)

    Box(
        modifier
            .padding(if (fullscreen) 0.dp else 6.dp)
            .clip(shape)
            .background(DeepInk)
            .border(
                width = if (fullscreen) 0.dp else 2.dp,
                color = if (fullscreen) Color.Transparent else Color(0xFF2A2118),
                shape = shape
            )
    ) {
        // Glass screen inset, like the curved front of a CRT.
        Box(
            Modifier
                .fillMaxSize()
                .padding(if (fullscreen) 0.dp else 10.dp)
                .clip(RoundedCornerShape(if (fullscreen) 0.dp else 14.dp))
                .background(Color.Black)
        ) {
            if (powerOn) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        LayoutInflater.from(context)
                            .inflate(R.layout.view_player, null) as PlayerView
                    },
                    update = { view -> view.player = player }
                )
            }

            // Signal state overlays.
            when {
                !powerOn -> StageMessage(
                    title = "TELEVISION OFF",
                    body = "Press OK to switch the set back on.",
                    accent = Amber,
                    actionLabel = "POWER ON",
                    onAction = onTogglePower
                )

                channel == null -> StageMessage(
                    title = "NO CHANNEL",
                    body = "Pick a station from the channel strip.",
                    accent = Amber
                )

                playerState.noSource -> NoSourcePanel(
                    channel = channel,
                    onOpenSettings = onOpenSettings
                )

                playerState.error != null -> StageMessage(
                    title = "SIGNAL LOST",
                    body = playerState.error,
                    accent = SignalRed,
                    actionLabel = "RETRY",
                    onAction = onRetry
                )

                playerState.isBuffering -> Box(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = accent, trackColor = Color.White.copy(alpha = 0.1f))
                        Spacer(Modifier.height(14.dp))
                        Text(
                            if (playerState.retrying) "RECONNECTING…" else "TUNING…",
                            color = Cream.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            letterSpacing = 3.sp
                        )
                    }
                }
            }

            // On-screen channel identification.
            if (powerOn && channel != null) {
                Row(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(18.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ink.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .background(
                                if (channel.isAvailable) SignalRed else Muted,
                                RoundedCornerShape(4.dp)
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "CH ${channelNumber.toString().padStart(2, '0')}",
                        color = Cream,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(channel.name, color = accent, fontSize = 11.sp, letterSpacing = 1.sp)
                    if (channel.demo) {
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "DEMO",
                            color = Ink,
                            fontSize = 9.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Teal)
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (powerOn) {
                CrtOverlay(Modifier.fillMaxSize(), enabled = crtEffects)
            }
        }
    }
}

@Composable
private fun NoSourcePanel(channel: Channel, onOpenSettings: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF101319), Color(0xFF06070B))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Rounded.Tv, null, tint = Amber.copy(alpha = 0.8f), modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                "NO AUTHORIZED SOURCE",
                color = Cream,
                fontSize = 18.sp,
                letterSpacing = 3.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "${channel.name} is tuned in, but no legitimate stream URL is configured for it. " +
                    "The reference site streams from protected media folders, so this app does not " +
                    "guess a URL. Add a source you are allowed to use in Settings.",
                color = Muted,
                fontSize = 13.sp,
                maxLines = 4,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.width(520.dp)
            )
            Spacer(Modifier.height(16.dp))
            FocusButton(onClick = onOpenSettings, accent = Amber) {
                Row(
                    Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Settings, null, tint = Amber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("CHANNEL SETUP", color = Cream, fontSize = 12.sp, letterSpacing = 2.sp)
                }
            }
        }
    }
}

@Composable
private fun StageMessage(
    title: String,
    body: String?,
    accent: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0B0D12), Color(0xFF05060A)))
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = accent, fontSize = 20.sp, letterSpacing = 4.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(body ?: "", color = Muted, fontSize = 13.sp, modifier = Modifier.width(440.dp))
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                FocusButton(onClick = onAction, accent = accent) {
                    Text(
                        actionLabel,
                        color = Cream,
                        fontSize = 12.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ControlBar(
    ui: com.zamantv.tv.TvUiState,
    playing: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onVolumeDown: () -> Unit,
    onVolumeUp: () -> Unit,
    onMute: () -> Unit,
    onFullscreen: () -> Unit,
    onGuide: () -> Unit,
    onSettings: () -> Unit,
    onFavorite: () -> Unit,
    isFavorite: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlKey(Icons.Rounded.SkipPrevious, "PREV") { onPrevious() }
            ControlKey(
                icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                label = if (playing) "PAUSE" else "PLAY",
                accent = Amber,
                size = 58
            ) { onPlayPause() }
            ControlKey(Icons.Rounded.SkipNext, "NEXT") { onNext() }
        }

        Spacer(Modifier.width(22.dp))
        Box(Modifier.width(1.dp).height(34.dp).background(Color.White.copy(alpha = 0.08f)))
        Spacer(Modifier.width(22.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlKey(Icons.Rounded.VolumeDown, "VOL -") { onVolumeDown() }
            ControlKey(
                if (ui.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                if (ui.muted) "MUTED" else "${(ui.volume * 100).toInt()}%",
                accent = if (ui.muted) SignalRed else Amber
            ) { onMute() }
            ControlKey(Icons.Rounded.VolumeUp, "VOL +") { onVolumeUp() }
        }

        Spacer(Modifier.width(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                Modifier
                    .width(120.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(if (ui.muted) 0f else ui.volume)
                        .fillMaxHeight()
                        .background(if (ui.muted) SignalRed else Amber)
                )
            }
            Text(
                if (ui.sleepMinutes > 0) "SLEEP ${ui.sleepRemainingSec / 60}M" else "STEREO · NICAM",
                color = Muted,
                fontSize = 9.sp,
                letterSpacing = 1.5.sp
            )
        }

        Spacer(Modifier.weight(1f))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ControlKey(
                if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                "FAVOURITE",
                accent = if (isFavorite) Amber else Muted
            ) { onFavorite() }
            ControlKey(Icons.Rounded.List, "GUIDE") { onGuide() }
            ControlKey(
                if (ui.fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                if (ui.fullscreen) "EXIT" else "FULL"
            ) { onFullscreen() }
            ControlKey(Icons.Rounded.Settings, "SETUP") { onSettings() }
        }
    }
}

@Composable
private fun ControlKey(
    icon: ImageVector,
    label: String,
    accent: Color = Cream,
    size: Int = 50,
    onClick: () -> Unit
) {
    FocusButton(onClick = onClick, accent = if (accent == Cream) Amber else accent) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, label, tint = accent, modifier = Modifier.size((size / 3.2).dp))
            Spacer(Modifier.height(3.dp))
            Text(label, color = accent.copy(alpha = 0.85f), fontSize = 8.sp, letterSpacing = 1.sp)
        }
    }
}
