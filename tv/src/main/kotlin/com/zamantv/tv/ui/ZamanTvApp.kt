package com.zamantv.tv.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zamantv.tv.TvMode
import com.zamantv.tv.TvScreen
import com.zamantv.tv.TvUiState
import com.zamantv.tv.TvViewModel
import com.zamantv.tv.data.Channel
import com.zamantv.tv.player.PlayerState
import com.zamantv.tv.ui.theme.Amber
import com.zamantv.tv.ui.theme.Cream
import com.zamantv.tv.ui.theme.Ink
import com.zamantv.tv.ui.theme.Muted
import com.zamantv.tv.ui.theme.Panel
import com.zamantv.tv.ui.theme.SignalRed
import com.zamantv.tv.ui.theme.Teal
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ZamanTvApp(viewModel: TvViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val current by viewModel.current.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val pin by viewModel.pin.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val connectedPhones by viewModel.connectedPhones.collectAsStateWithLifecycle()
    val lanAddress by viewModel.lanAddress.collectAsStateWithLifecycle()
    val serverRunning by viewModel.serverRunning.collectAsStateWithLifecycle()

    // Dismiss the boot screen as soon as the line-up is in memory (usually well under a
    // second) instead of always waiting a fixed delay, so startup feels instant. A slow
    // catalogue still cannot leave the TV on the boot card forever.
    LaunchedEffect(channels.isNotEmpty()) {
        if (channels.isNotEmpty()) {
            if (ui.bootAnimation) delay(450)
            viewModel.markBooted()
            return@LaunchedEffect
        }
        delay(4_000)
        viewModel.markBooted()
    }

    if (!ui.modeResolved) {
        Box(Modifier.fillMaxSize().background(Ink)) { BootOverlay() }
        return
    }

    if (ui.viewMode == TvMode.ORIGINAL) {
        OriginalSiteShell(
            viewModel = viewModel,
            ui = ui,
            channels = channels,
            current = current,
            pin = pin,
            pairedDevices = pairedDevices,
            connectedPhones = connectedPhones,
            lanAddress = lanAddress,
            serverRunning = serverRunning
        )
        return
    }

    val channelNumber = channels.indexOfFirst { it.id == current?.id }.let { if (it < 0) 1 else it + 1 }
    val isFavorite = current?.let { ui.favorites.contains(it.id) } == true
    // While a full-screen panel is open, its own controls must be the only focus
    // targets, otherwise D-pad focus can wander behind the overlay.
    val chromeVisible = ui.screen == TvScreen.PLAYER && !ui.showPairing && !ui.editingCatalog

    Box(Modifier.fillMaxSize().background(Ink)) {
        RoomBackdrop()

        Column(Modifier.fillMaxSize()) {
            if (!ui.fullscreen && chromeVisible) {
                TopBar(
                    deviceName = "ZAMAN TV",
                    connectedPhones = connectedPhones,
                    sleepLabel = if (ui.sleepMinutes > 0) "${ui.sleepRemainingSec / 60}:${(ui.sleepRemainingSec % 60).toString().padStart(2, '0')}" else null,
                    onPair = { viewModel.showPairing(true) },
                    onGuide = { viewModel.openScreen(TvScreen.GUIDE) },
                    onSettings = { viewModel.openScreen(TvScreen.SETTINGS) }
                )
            }

            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (!ui.fullscreen && chromeVisible) {
                    ChannelRail(
                        channels = channels,
                        currentId = current?.id,
                        favorites = ui.favorites,
                        modifier = Modifier.width(330.dp).fillMaxHeight(),
                        onSelect = viewModel::tune
                    )
                }
                PlayerStage(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    channel = current,
                    player = viewModel.engine.player,
                    playerState = playerState,
                    powerOn = ui.powerOn,
                    fullscreen = ui.fullscreen,
                    crtEffects = ui.crtEffects,
                    channelNumber = channelNumber,
                    onRetry = { viewModel.retry() },
                    onOpenSettings = { viewModel.openScreen(TvScreen.SETTINGS) },
                    onTogglePower = { viewModel.togglePower() }
                )
            }

            if (!ui.fullscreen && chromeVisible) {
                ControlBar(
                    ui = ui,
                    playing = playerState.isPlaying,
                    onPrevious = viewModel::previousChannel,
                    onPlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::nextChannel,
                    onVolumeDown = { viewModel.adjustVolume(-0.05f) },
                    onVolumeUp = { viewModel.adjustVolume(0.05f) },
                    onMute = viewModel::toggleMute,
                    onFullscreen = viewModel::toggleFullscreen,
                    onGuide = { viewModel.openScreen(TvScreen.GUIDE) },
                    onSettings = { viewModel.openScreen(TvScreen.SETTINGS) },
                    onFavorite = { current?.let { viewModel.toggleFavorite(it.id) } },
                    isFavorite = isFavorite
                )
            }
        }

        // In fullscreen the only chrome is a discreet exit control.
        if (ui.fullscreen) {
            FocusButton(
                onClick = viewModel::toggleFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(24.dp),
                accent = Amber
            ) {
                Text(
                    "EXIT FULL SCREEN",
                    color = Cream,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }

        when (ui.screen) {
            TvScreen.GUIDE -> GuideScreen(
                channels = channels,
                currentId = current?.id,
                favorites = ui.favorites,
                recents = ui.recents,
                onSelect = { id ->
                    viewModel.tune(id)
                    viewModel.openScreen(TvScreen.PLAYER)
                },
                onClose = { viewModel.openScreen(TvScreen.PLAYER) }
            )

            TvScreen.SETTINGS -> SettingsScreen(
                ui = ui,
                lanAddress = lanAddress,
                port = viewModel.controlPort,
                pairedDevices = pairedDevices,
                connectedPhones = connectedPhones,
                serverRunning = serverRunning,
                onClose = { viewModel.openScreen(TvScreen.PLAYER) },
                onToggleCrt = viewModel::setCrt,
                onToggleBoot = viewModel::setBootAnimation,
                onSleep = viewModel::setSleep,
                onEditCatalog = viewModel::editCatalog,
                onApplyCatalog = viewModel::applyCatalogUrl,
                onUnpairAll = viewModel::unpairAll,
                onRotatePin = viewModel::rotatePin,
                viewMode = ui.viewMode,
                onSetViewMode = viewModel::setViewMode,
                onOpenSiteDiagnostics = {
                    viewModel.openScreen(TvScreen.PLAYER)
                    viewModel.showSiteDiagnostics(true)
                }
            )

            TvScreen.PLAYER -> Unit
        }

        if (ui.showPairing) {
            PairOverlay(
                deviceName = "Zaman TV",
                pin = pin,
                lanAddress = lanAddress,
                port = viewModel.controlPort,
                pairedDevices = pairedDevices,
                connectedPhones = connectedPhones,
                serverRunning = serverRunning,
                onRotatePin = viewModel::rotatePin,
                onUnpairAll = viewModel::unpairAll,
                onClose = { viewModel.showPairing(false) }
            )
        }

        if (!ui.booted) {
            BootOverlay()
        }

        ui.message?.let { message ->
            MessageStrip(message, Modifier.align(Alignment.BottomCenter).padding(bottom = 120.dp))
        }
    }
}

@Composable
private fun OriginalSiteShell(
    viewModel: TvViewModel,
    ui: TvUiState,
    channels: List<Channel>,
    current: Channel?,
    pin: String,
    pairedDevices: List<String>,
    connectedPhones: Int,
    lanAddress: String?,
    serverRunning: Boolean
) {
    val stationNames by viewModel.site.stationNames.collectAsStateWithLifecycle()
    val siteChannels = remember(channels, stationNames) {
        channels
            .filter { it.id in SITE_CHANNEL_IDS }
            .map { channel ->
                channel.copy(
                    name = stationNames[channel.id] ?: channel.name,
                    siteOwnedPlayback = true
                )
            }
    }
    val chromeVisible = ui.screen == TvScreen.PLAYER &&
        !ui.fullscreen && !ui.showPairing && !ui.editingCatalog &&
        !ui.showSiteMenu && !ui.showSiteDiagnostics
    val isFavorite = current?.let { ui.favorites.contains(it.id) } == true

    Box(Modifier.fillMaxSize().background(Ink)) {
        RoomBackdrop()

        Column(Modifier.fillMaxSize()) {
            if (chromeVisible) {
                TopBar(
                    deviceName = "ZAMAN TV",
                    connectedPhones = connectedPhones,
                    sleepLabel = if (ui.sleepMinutes > 0) {
                        "${ui.sleepRemainingSec / 60}:${(ui.sleepRemainingSec % 60).toString().padStart(2, '0')}"
                    } else null,
                    onPair = { viewModel.showPairing(true) },
                    onGuide = { viewModel.openScreen(TvScreen.GUIDE) },
                    onSettings = { viewModel.openScreen(TvScreen.SETTINGS) }
                )
            }

            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (chromeVisible) {
                    ChannelRail(
                        channels = siteChannels,
                        currentId = current?.id,
                        favorites = ui.favorites,
                        modifier = Modifier.width(330.dp).fillMaxHeight(),
                        onSelect = viewModel::tune
                    )
                }
                OriginalSiteScreen(
                    controller = viewModel.site,
                    showMenu = ui.showSiteMenu,
                    showDiagnostics = ui.showSiteDiagnostics,
                    onMenu = viewModel::showSiteMenu,
                    onShowDiagnostics = viewModel::showSiteDiagnostics,
                    onOpenSettings = { viewModel.openScreen(TvScreen.SETTINGS) },
                    onSwitchToNative = { viewModel.setViewMode(TvMode.NATIVE) },
                    crtEffects = ui.crtEffects,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }

            if (chromeVisible) {
                ControlBar(
                    ui = ui,
                    playing = ui.sitePlaying,
                    onPrevious = viewModel::previousChannel,
                    onPlayPause = viewModel::togglePlayPause,
                    onNext = viewModel::nextChannel,
                    onVolumeDown = { viewModel.adjustVolume(-0.05f) },
                    onVolumeUp = { viewModel.adjustVolume(0.05f) },
                    onMute = viewModel::toggleMute,
                    onFullscreen = viewModel::toggleFullscreen,
                    onGuide = { viewModel.openScreen(TvScreen.GUIDE) },
                    onSettings = { viewModel.openScreen(TvScreen.SETTINGS) },
                    onFavorite = { current?.let { viewModel.toggleFavorite(it.id) } },
                    isFavorite = isFavorite
                )
            }
        }

        if (ui.fullscreen) {
            FocusButton(
                onClick = viewModel::toggleFullscreen,
                modifier = Modifier.align(Alignment.TopEnd).padding(24.dp),
                accent = Amber
            ) {
                Text(
                    "EXIT FULL SCREEN",
                    color = Cream,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                )
            }
        }

        if (ui.screen == TvScreen.SETTINGS) {
            SettingsScreen(
                ui = ui,
                lanAddress = lanAddress,
                port = viewModel.controlPort,
                pairedDevices = pairedDevices,
                connectedPhones = connectedPhones,
                serverRunning = serverRunning,
                onClose = { viewModel.openScreen(TvScreen.PLAYER) },
                onToggleCrt = viewModel::setCrt,
                onToggleBoot = viewModel::setBootAnimation,
                onSleep = viewModel::setSleep,
                onEditCatalog = viewModel::editCatalog,
                onApplyCatalog = viewModel::applyCatalogUrl,
                onUnpairAll = viewModel::unpairAll,
                onRotatePin = viewModel::rotatePin,
                viewMode = ui.viewMode,
                onSetViewMode = viewModel::setViewMode,
                onOpenSiteDiagnostics = {
                    viewModel.openScreen(TvScreen.PLAYER)
                    viewModel.showSiteDiagnostics(true)
                }
            )
        }

        if (ui.screen == TvScreen.GUIDE) {
            GuideScreen(
                channels = siteChannels,
                currentId = current?.id,
                favorites = ui.favorites,
                recents = ui.recents,
                onSelect = { id ->
                    viewModel.tune(id)
                    viewModel.openScreen(TvScreen.PLAYER)
                },
                onClose = { viewModel.openScreen(TvScreen.PLAYER) }
            )
        }

        if (ui.showPairing) {
            PairOverlay(
                deviceName = "Zaman TV",
                pin = pin,
                lanAddress = lanAddress,
                port = viewModel.controlPort,
                pairedDevices = pairedDevices,
                connectedPhones = connectedPhones,
                serverRunning = serverRunning,
                onRotatePin = viewModel::rotatePin,
                onUnpairAll = viewModel::unpairAll,
                onClose = { viewModel.showPairing(false) }
            )
        }

        if (!ui.booted) {
            BootOverlay()
        }

        ui.message?.let { message ->
            MessageStrip(message, Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp))
        }
    }
}

private val SITE_CHANNEL_IDS = setOf("spacetoon", "spacepower", "arteenz", "mbc3")

@Composable
private fun TopBar(
    deviceName: String,
    connectedPhones: Int,
    sleepLabel: String?,
    onPair: () -> Unit,
    onGuide: () -> Unit,
    onSettings: () -> Unit
) {
    val clock = rememberClock()
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 26.dp, end = 22.dp, top = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "ZAMAN",
                color = Cream,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 7.sp
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "TV",
                color = Amber,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 3.sp
            )
        }
        Spacer(Modifier.width(14.dp))
        SignalBars()
        Spacer(Modifier.width(14.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(SignalRed.copy(alpha = 0.16f))
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(5.dp).background(SignalRed, RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(5.dp))
                Text("ON AIR", color = SignalRed, fontSize = 9.sp, letterSpacing = 1.5.sp)
            }
        }

        Spacer(Modifier.weight(1f))

        if (sleepLabel != null) {
            Text(
                "SLEEP $sleepLabel",
                color = Amber,
                fontSize = 10.sp,
                letterSpacing = 1.5.sp,
                modifier = Modifier.padding(end = 18.dp)
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                clock,
                color = Cream,
                fontSize = 20.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.sp
            )
            Text(
                SimpleDateFormat("EEE d MMM", Locale.US).format(Date()).uppercase(),
                color = Muted,
                fontSize = 9.sp,
                letterSpacing = 2.sp
            )
        }

        Spacer(Modifier.width(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FocusButton(onClick = onPair, accent = Teal) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PhoneAndroid, null, tint = Teal, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(
                        if (connectedPhones > 0) "$connectedPhones CONNECTED" else "CONNECT PHONE",
                        color = Cream,
                        fontSize = 9.sp,
                        letterSpacing = 1.5.sp
                    )
                }
            }
            FocusButton(onClick = onGuide) {
                Icon(
                    Icons.Rounded.List,
                    "Guide",
                    tint = Cream,
                    modifier = Modifier.padding(11.dp).size(17.dp)
                )
            }
            FocusButton(onClick = onSettings) {
                Icon(
                    Icons.Rounded.Settings,
                    "Settings",
                    tint = Cream,
                    modifier = Modifier.padding(11.dp).size(17.dp)
                )
            }
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp)
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    listOf(Amber.copy(alpha = 0.35f), Color.White.copy(alpha = 0.06f), Color.Transparent)
                )
            )
    )
}

@Composable
private fun SignalBars() {
    Row(
        Modifier.height(16.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp)
    ) {
        listOf(5, 8, 11, 14).forEachIndexed { index, height ->
            Box(
                Modifier
                    .width(3.dp)
                    .height(height.dp)
                    .background(if (index == 3) Amber.copy(alpha = 0.35f) else Amber)
            )
        }
    }
}

@Composable
private fun rememberClock(): String {
    var text by remember { mutableStateOf(currentTime()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            text = currentTime()
        }
    }
    return text
}

private fun currentTime(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

@Composable
private fun MessageStrip(message: String, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Panel.copy(alpha = 0.96f))
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(message, color = Cream, fontSize = 12.sp, letterSpacing = 0.5.sp)
    }
}

@Composable
private fun BootOverlay() {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 2_000))
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF030406)), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "ZAMAN TV",
                color = Cream.copy(alpha = 0.4f + progress.value * 0.6f),
                fontSize = 34.sp,
                letterSpacing = 12.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .width((320 * progress.value).dp)
                    .height(2.dp)
                    .background(Amber.copy(alpha = 0.85f))
            )
            Spacer(Modifier.height(14.dp))
            Text(
                "WARMING UP THE PICTURE TUBE",
                color = Muted,
                fontSize = 10.sp,
                letterSpacing = 3.sp
            )
        }
    }
}
