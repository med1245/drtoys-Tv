package com.zamantv.remote.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zamantv.remote.RemoteViewModel
import com.zamantv.remote.net.RemoteClient
import com.zamantv.remote.ui.theme.Night

@Composable
fun RemoteApp(viewModel: RemoteViewModel) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val tv by viewModel.tvState.collectAsStateWithLifecycle()
    val channels by viewModel.channels.collectAsStateWithLifecycle()
    val saved by viewModel.savedTv.collectAsStateWithLifecycle()
    val nearby by viewModel.nearby.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    var scanning by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }

    val connected = connection.phase == RemoteClient.Phase.CONNECTED
    val showRemote = connected || connection.phase == RemoteClient.Phase.RECONNECTING

    LaunchedEffect(connected) {
        if (connected) {
            scanning = false
            picker = false
        }
    }

    BackHandler(enabled = scanning || picker) {
        scanning = false
        picker = false
    }

    Box(Modifier.fillMaxSize().background(Night)) {
        when {
            scanning -> QrScannerScreen(
                onResult = { raw ->
                    if (viewModel.pairWithQr(raw)) scanning = false
                },
                onClose = { scanning = false }
            )

            showRemote -> RemoteControlScreen(
                connection = connection,
                tv = tv,
                channels = channels,
                onSend = { action -> viewModel.send(action) },
                onSetChannel = { id -> viewModel.send(com.zamantv.shared.RemoteAction.SET_CHANNEL, id) },
                onOpenChannelList = { picker = true },
                onDisconnect = {
                    viewModel.disconnect()
                    viewModel.refreshNearby()
                }
            )

            else -> ConnectScreen(
                saved = saved,
                nearby = nearby,
                connection = connection,
                status = status,
                busy = busy,
                onScanQr = { viewModel.clearStatus(); scanning = true },
                onConnectCode = { code -> viewModel.connectWithCode(code) },
                onSelectNearby = { device -> viewModel.selectNearby(device) },
                onReconnect = { viewModel.connect(it) },
                onForget = { viewModel.forget() },
                onRefreshNearby = { viewModel.refreshNearby() }
            )
        }

        if (picker && showRemote) {
            ChannelPickerOverlay(
                channels = channels,
                currentId = tv.channelId,
                onSelect = { id ->
                    viewModel.send(com.zamantv.shared.RemoteAction.SET_CHANNEL, id)
                    picker = false
                },
                onClose = { picker = false }
            )
        }
    }
}
