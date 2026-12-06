package com.zamantv.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zamantv.remote.net.RemoteClient
import com.zamantv.remote.ui.theme.Amber
import com.zamantv.remote.ui.theme.Coral
import com.zamantv.remote.ui.theme.Cream
import com.zamantv.remote.ui.theme.Night
import com.zamantv.remote.ui.theme.Panel
import com.zamantv.remote.ui.theme.PanelHi
import com.zamantv.remote.ui.theme.Sand
import com.zamantv.remote.ui.theme.Teal
import com.zamantv.shared.ChannelInfo
import com.zamantv.shared.RemoteAction
import com.zamantv.shared.TvSnapshot

@Composable
fun RemoteControlScreen(
    connection: RemoteClient.Connection,
    tv: TvSnapshot,
    channels: List<ChannelInfo>,
    onSend: (RemoteAction) -> Unit,
    onSetChannel: (String) -> Unit,
    onOpenChannelList: () -> Unit,
    onDisconnect: () -> Unit
) {
    val connected = connection.phase == RemoteClient.Phase.CONNECTED
    val reconnect = connection.phase == RemoteClient.Phase.RECONNECTING || connection.phase == RemoteClient.Phase.CONNECTING
    val activeChannel = channels.firstOrNull { it.id == tv.channelId }
    val accent = activeChannel?.accent.toColorSafe()

    Column(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0D1017), Night, Color(0xFF05060A)))
            )
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(18.dp))

        // Connection header
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (connected) Teal.copy(alpha = 0.16f) else Coral.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PhoneAndroid, null, tint = if (connected) Teal else Coral, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    connection.deviceName,
                    color = Cream,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(6.dp)
                            .background(if (connected) Teal else Amber, CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            connected -> "Connected over Wi-Fi"
                            reconnect -> "Reconnecting…"
                            else -> "Disconnected"
                        },
                        color = Sand,
                        fontSize = 11.sp
                    )
                }
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Panel)
                    .clickable(onClick = onDisconnect)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text("Disconnect", color = Sand, fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(16.dp))

        // Now playing
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.22f), Panel, Panel)
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(22.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.22f))
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    activeChannel?.logoText ?: "TV",
                    color = Cream,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (tv.powerOn) "NOW PLAYING" else "TELEVISION OFF",
                    color = Sand,
                    fontSize = 9.sp,
                    letterSpacing = 1.5.sp
                )
                Text(
                    if (tv.channelName.isNotBlank()) tv.channelName else "No channel",
                    color = Cream,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        !tv.powerOn -> "Press power to switch it on"
                        tv.error == "no_source" -> "No authorized source on this channel"
                        tv.error != null -> "Signal problem — check the TV"
                        tv.playing -> "Playing · ${(tv.volume * 100).toInt()}% volume"
                        else -> "Paused · ${(tv.volume * 100).toInt()}% volume"
                    },
                    color = if (tv.error != null) Coral else Sand,
                    fontSize = 11.sp
                )
            }
            if (tv.muted) {
                Icon(Icons.Rounded.VolumeOff, null, tint = Coral, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(14.dp))

        // Channel chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(channels, key = { it.id }) { channel ->
                    val selected = channel.id == tv.channelId
                    val chipAccent = channel.accent.toColorSafe()
                    Column(
                        Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) chipAccent.copy(alpha = 0.20f) else Panel)
                            .border(
                                1.dp,
                                if (selected) chipAccent.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.05f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { onSetChannel(channel.id) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            channel.logoText,
                            color = if (channel.available) Cream else Sand,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            channel.name,
                            color = Sand,
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Amber.copy(alpha = 0.16f))
                    .clickable(onClick = onOpenChannelList),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.List, "All channels", tint = Amber, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(Modifier.height(18.dp))

        // Directional pad. Mapping is intentional and documented in the app:
        // up/down tune channels, left/right trim volume, OK pauses/plays.
        Box(
            Modifier
                .fillMaxWidth()
                .height(278.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(
                    Brush.verticalGradient(listOf(PanelHi, Panel))
                )
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(34.dp))
        ) {
            PadKey(
                icon = Icons.Rounded.ArrowUpward,
                label = "CH +",
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp)
            ) { onSend(RemoteAction.CHANNEL_NEXT) }
            PadKey(
                icon = Icons.Rounded.ArrowDownward,
                label = "CH −",
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
            ) { onSend(RemoteAction.CHANNEL_PREV) }
            PadKey(
                icon = Icons.Rounded.KeyboardArrowLeft,
                label = "VOL −",
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
            ) { onSend(RemoteAction.VOLUME_DOWN) }
            PadKey(
                icon = Icons.Rounded.KeyboardArrowRight,
                label = "VOL +",
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)
            ) { onSend(RemoteAction.VOLUME_UP) }

            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(listOf(Amber, Color(0xFFC98A2A)))
                        )
                        .clickable { onSend(RemoteAction.SELECT) },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            if (tv.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            null,
                            tint = Night,
                            modifier = Modifier.size(30.dp)
                        )
                        Text("OK", color = Night, fontSize = 10.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (tv.playing) "PAUSE" else "PLAY",
                    color = Sand,
                    fontSize = 9.sp,
                    letterSpacing = 2.sp
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Volume + channel rockers
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Rocker(
                icon = Icons.Rounded.SkipPrevious,
                title = "Previous",
                modifier = Modifier.weight(1f)
            ) { onSend(RemoteAction.CHANNEL_PREV) }
            Rocker(
                icon = Icons.Rounded.SkipNext,
                title = "Next",
                modifier = Modifier.weight(1f)
            ) { onSend(RemoteAction.CHANNEL_NEXT) }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Panel)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundKey(Icons.Rounded.VolumeUp, "Volume down") { onSend(RemoteAction.VOLUME_DOWN) }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("VOLUME", color = Sand, fontSize = 9.sp, letterSpacing = 1.5.sp)
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (tv.muted) "MUTED" else "${(tv.volume * 100).toInt()}%",
                        color = if (tv.muted) Coral else Amber,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(if (tv.muted) 0f else tv.volume)
                            .height(6.dp)
                            .background(if (tv.muted) Coral else Amber)
                    )
                }
            }
            RoundKey(Icons.Rounded.VolumeUp, "Volume up") { onSend(RemoteAction.VOLUME_UP) }
        }

        Spacer(Modifier.height(14.dp))

        // Action grid
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionKey(Icons.Rounded.ArrowBack, "Back", Modifier.weight(1f)) { onSend(RemoteAction.BACK) }
            ActionKey(Icons.Rounded.Home, "Home", Modifier.weight(1f)) { onSend(RemoteAction.HOME) }
            ActionKey(Icons.Rounded.List, "Guide", Modifier.weight(1f)) { onSend(RemoteAction.OPEN_GUIDE) }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionKey(Icons.Rounded.Fullscreen, "Full screen", Modifier.weight(1f)) { onSend(RemoteAction.FULLSCREEN) }
            ActionKey(Icons.Rounded.VolumeOff, "Mute", Modifier.weight(1f)) { onSend(RemoteAction.MUTE) }
            ActionKey(
                Icons.Rounded.PowerSettingsNew,
                "Power",
                Modifier.weight(1f),
                tint = Coral
            ) { onSend(RemoteAction.POWER) }
        }

        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Wifi, null, tint = Teal.copy(alpha = 0.8f), modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "Local Wi-Fi control · no internet needed",
                color = Sand.copy(alpha = 0.7f),
                fontSize = 10.sp
            )
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun PadKey(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(Panel)
            .border(1.dp, Color.White.copy(alpha = 0.07f), CircleShape)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, label, tint = Cream, modifier = Modifier.size(22.dp))
        Text(label, color = Sand, fontSize = 8.sp, letterSpacing = 1.sp)
    }
}

@Composable
private fun RoundKey(icon: ImageVector, description: String, onClick: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(PanelHi)
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Cream, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun Rocker(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Panel)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, title, tint = Amber, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(title, color = Cream, fontSize = 12.sp)
    }
}

@Composable
private fun ActionKey(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    tint: Color = Cream,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Panel)
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = Sand, fontSize = 9.sp, maxLines = 1)
    }
}

private fun String?.toColorSafe(fallback: Color = Amber): Color =
    runCatching { Color(android.graphics.Color.parseColor(this ?: "")) }.getOrDefault(fallback)
