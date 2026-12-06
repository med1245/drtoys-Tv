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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private var host: String = ""
    private var port: Int = ZamanProtocol.DEFAULT_PORT
    private var pairJob: Job? = null

    /** The television the user picked from the "on this network" list. */
    private var selected: DiscoveredTv? = null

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

    fun selectNearby(device: DiscoveredTv) {
        selected = device
        _status.value = "Selected ${device.name}. Enter the 6-digit code shown on the TV."
    }

    /**
     * Pairs using only the 6-digit code from the TV screen.
     *
     * The TV's address never has to be typed: it is resolved either from the
     * television the user picked in the nearby list, from a previous pairing, or by
     * finding it through network discovery. QR pairing stays the fastest path.
     */
    fun connectWithCode(code: String) {
        val pin = code.filter(Char::isDigit)
        if (pin.length != 6) {
            _status.value = "Enter the 6-digit code shown on the TV."
            return
        }
        if (pairJob?.isActive == true) return
        pairJob = viewModelScope.launch {
            _busy.value = true
            _status.value = "Looking for your TV…"
            try {
                val candidates = linkedSetOf<Pair<String, Int>>()
                selected?.let { candidates += it.host to it.port }
                nearby.value.forEach { candidates += it.host to it.port }
                savedTv.value?.let { candidates += it.host to it.port }

                if (candidates.isEmpty()) {
                    // Nothing nearby yet: sweep the network for a few seconds.
                    _nearby.value = emptyList()
                    discovery.start(
                        onDevice = { device ->
                            _nearby.value = (_nearby.value.filterNot { it.host == device.host } + device)
                                .sortedBy { it.name }
                        }
                    )
                    withTimeoutOrNull(6_000) { nearby.first { it.isNotEmpty() } }
                    discovery.stop()
                    nearby.value.forEach { candidates += it.host to it.port }
                }

                if (candidates.isEmpty()) {
                    _status.value = "No Zaman TV found on this Wi-Fi. Open Zaman TV → Connect Phone " +
                        "on the television, or scan its QR code."
                    return@launch
                }

                _status.value = "Pairing with the TV…"
                var wrongCode = false
                var reachedSomething = false

                for ((candidateHost, candidatePort) in candidates) {
                    host = candidateHost
                    port = candidatePort
                    client.connectWithPin(candidateHost, candidatePort, pin)
                    val outcome = withTimeoutOrNull(9_000) {
                        client.connection.first {
                            it.phase == RemoteClient.Phase.CONNECTED ||
                                it.phase == RemoteClient.Phase.FAILED
                        }
                    }
                    if (outcome == null) {
                        client.cancelAttempt()
                        continue
                    }
                    if (outcome.phase == RemoteClient.Phase.CONNECTED) {
                        selected = null
                        _status.value = null
                        return@launch
                    }
                    reachedSomething = true
                    if (outcome.errorCode == "bad_pin") {
                        wrongCode = true
                        break
                    }
                    client.cancelAttempt()
                    delay(200)
                }

                _status.value = when {
                    wrongCode -> "That code is wrong or has expired. Check the TV screen for the current code."
                    reachedSomething -> "The TV answered but refused the pairing. Rotate the code on the TV and try again."
                    else -> "The TV did not answer. Keep Zaman TV open on the television and both devices on the same Wi-Fi."
                }
            } finally {
                _busy.value = false
            }
        }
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
        selected = null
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

    override fun onCleared() {
        pairJob?.cancel()
        discovery.stop()
        client.release()
        super.onCleared()
    }
}
