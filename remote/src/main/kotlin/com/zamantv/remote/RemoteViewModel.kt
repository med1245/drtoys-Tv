package com.zamantv.remote

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zamantv.remote.data.RemotePrefs
import com.zamantv.remote.data.SavedTv
import com.zamantv.remote.net.DeviceDiscovery
import com.zamantv.remote.net.DiscoveredTv
import com.zamantv.remote.net.RemoteClient
import com.zamantv.shared.PairingPayload
import com.zamantv.shared.RemoteAction
import com.zamantv.shared.ZamanProtocol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RemoteViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = RemotePrefs(application)
    private val discovery = DeviceDiscovery(application)
    val client = RemoteClient(viewModelScope)

    val connection = client.connection
    val tvState = client.tvState
    val channels = client.channels

    val savedTv: StateFlow<SavedTv?> = prefs.savedTv.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        null
    )

    private val _nearby = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val nearby: StateFlow<List<DiscoveredTv>> = _nearby.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private var host: String = ""
    private var port: Int = ZamanProtocol.DEFAULT_PORT

    init {
        client.onTokenIssued = { token, deviceName ->
            viewModelScope.launch {
                if (host.isNotBlank()) prefs.save(host, port, token, deviceName)
            }
        }
        refreshNearby()
    }

    fun refreshNearby() {
        _nearby.value = emptyList()
        discovery.start(
            onDevice = { device ->
                _nearby.value = (_nearby.value.filterNot { it.host == device.host } + device)
                    .sortedBy { it.name }
            },
            onFinished = { message -> if (_nearby.value.isEmpty()) _status.value = message }
        )
    }

    fun pairWithPin(hostInput: String, portInput: Int?, pin: String) {
        val parsed = parseHost(hostInput, portInput)
        if (parsed == null) {
            _status.value = "Enter the TV address shown in Zaman TV → Connect Phone."
            return
        }
        if (pin.length < 4) {
            _status.value = "Enter the 6-digit pairing PIN."
            return
        }
        host = parsed.first
        port = parsed.second
        _status.value = null
        client.connectWithPin(host, port, pin)
    }

    fun pairWithQr(raw: String): Boolean {
        val payload = PairingPayload.parse(raw)
        if (payload == null) {
            _status.value = "That QR code is not a Zaman TV pairing code."
            return false
        }
        host = payload.host
        port = payload.port
        _status.value = null
        client.connectWithPin(payload.host, payload.port, payload.pin)
        return true
    }

    fun connect(saved: SavedTv) {
        host = saved.host
        port = saved.port
        _status.value = null
        client.connectWithToken(saved.host, saved.port, saved.token)
    }

    fun disconnect() = client.disconnect()

    fun forget() {
        client.disconnect()
        viewModelScope.launch { prefs.forget() }
    }

    fun send(action: RemoteAction, channelId: String? = null) {
        if (!client.send(action, channelId)) {
            _status.value = "Command not sent: the TV is not connected."
        }
    }

    fun clearStatus() {
        _status.value = null
    }

    private fun parseHost(input: String, explicitPort: Int?): Pair<String, Int>? {
        val trimmed = input.trim().removePrefix("http://").removePrefix("https://").trimEnd('/')
        if (trimmed.isEmpty()) return null
        val withPort = trimmed.split(':')
        val hostPart = withPort.first().trim()
        if (hostPart.isEmpty()) return null
        val port = explicitPort
            ?: withPort.getOrNull(1)?.toIntOrNull()
            ?: ZamanProtocol.DEFAULT_PORT
        return hostPart to port
    }

    override fun onCleared() {
        discovery.stop()
        client.release()
        super.onCleared()
    }
}
