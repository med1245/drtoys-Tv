package com.zamantv.tv.control

import android.content.Context
import android.os.Build
import com.zamantv.shared.ChannelInfo
import com.zamantv.shared.TvSnapshot
import com.zamantv.shared.ZamanProtocol
import com.zamantv.tv.data.TvPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Owns everything related to being controlled by a phone: pairing state, the
 * local server, and local-network advertisement. One instance per app process,
 * created by [com.zamantv.tv.ZamanTvApplication].
 */
class ControlHub(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val deviceName: String = "Zaman TV · ${Build.MODEL ?: "Living Room"}"
    val prefs = TvPrefs(appContext)
    val pairing = PairingManager(prefs, scope)

    private var knownChannels: List<ChannelInfo> = emptyList()

    private val server = ControlServer(
        deviceName = deviceName,
        pairing = pairing,
        scope = scope,
        channelsProvider = { knownChannels }
    )

    private val nsd = NsdAdvertiser(appContext)

    val pin: StateFlow<String> = pairing.pin
    val pairedDevices: StateFlow<List<String>> = pairing.pairedDevices
    val connectedPhones: StateFlow<Int> = server.connectedPhones
    val commands: SharedFlow<RemoteCommand> = server.commands

    private val _lanAddress = MutableStateFlow<String?>(null)
    val lanAddress: StateFlow<String?> = _lanAddress.asStateFlow()

    private val _serverRunning = MutableStateFlow(false)
    val serverRunning: StateFlow<Boolean> = _serverRunning.asStateFlow()

    val port: Int get() = server.boundPort

    /**
     * Starts the control plane on background threads. Called from Application.onCreate,
     * so it must return immediately and must never let an exception reach the caller.
     */
    fun startAsync() {
        scope.launch {
            runCatching {
                pairing.start()
            }.onFailure { android.util.Log.w("ControlHub", "pairing start failed", it) }

            val running = runCatching { server.start(ZamanProtocol.DEFAULT_PORT) }
                .getOrElse {
                    android.util.Log.e("ControlHub", "control server failed to bind", it)
                    false
                }
            _serverRunning.value = running
            if (running) {
                refreshAddress()
                runCatching {
                    nsd.start(server.boundPort, deviceName, requiresPin = true)
                }.onFailure { android.util.Log.w("ControlHub", "NSD advert failed", it) }
            }
        }
    }

    fun start() = startAsync()

    fun setChannels(channels: List<ChannelInfo>) {
        knownChannels = channels
        server.publishChannels()
    }

    fun publish(state: TvSnapshot) = server.publish(state)

    fun rotatePin() = pairing.rotatePin()

    fun unpairAll() {
        pairing.unpairAll()
        rotatePin()
    }

    fun stop() {
        nsd.stop()
        server.stop()
        _serverRunning.value = false
    }

    /** Re-reads the LAN address (DHCP may change it after startup). */
    fun refreshAddress() {
        _lanAddress.value = findLanAddress()
    }

    private fun findLanAddress(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .asSequence()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList().asSequence() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()
}
