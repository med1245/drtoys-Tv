package com.zamantv.remote.net

import android.util.Log
import com.zamantv.shared.ChannelInfo
import com.zamantv.shared.Messages
import com.zamantv.shared.RemoteAction
import com.zamantv.shared.TvSnapshot
import com.zamantv.shared.ZamanProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.min

/**
 * WebSocket client for one television.
 *
 * Lifecycle:
 *  - [connectWithPin] for a fresh pairing (PIN from the TV screen or QR code),
 *  - [connectWithToken] for silent reconnection from a saved token,
 *  - automatic reconnection with backoff after a network drop.
 */
class RemoteClient(private val scope: CoroutineScope) {

    enum class Phase { IDLE, CONNECTING, CONNECTED, RECONNECTING, FAILED }

    data class Connection(
        val phase: Phase = Phase.IDLE,
        val deviceName: String = "Zaman TV",
        val message: String? = null,
        /** Machine-readable reason from the TV (`bad_pin`, `unauthorized`, …). */
        val errorCode: String? = null
    )

    private data class Target(
        val host: String,
        val port: Int,
        val pin: String?,
        val token: String?
    )

    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _connection = MutableStateFlow(Connection())
    val connection: StateFlow<Connection> = _connection.asStateFlow()

    private val _tvState = MutableStateFlow(TvSnapshot.OFF)
    val tvState: StateFlow<TvSnapshot> = _tvState.asStateFlow()

    private val _channels = MutableStateFlow<List<ChannelInfo>>(emptyList())
    val channels: StateFlow<List<ChannelInfo>> = _channels.asStateFlow()

    var onTokenIssued: ((String, String) -> Unit)? = null
    var onTvName: ((String) -> Unit)? = null

    private var socket: WebSocket? = null
    private var target: Target? = null
    private var manualClose = false
    private var attempts = 0
    private var reconnectJob: Job? = null

    fun connectWithPin(host: String, port: Int, pin: String) {
        target = Target(host, port, pin, null)
        manualClose = false
        attempts = 0
        open()
    }

    fun connectWithToken(host: String, port: Int, token: String) {
        target = Target(host, port, null, token)
        manualClose = false
        attempts = 0
        open()
    }

    fun disconnect() {
        manualClose = true
        reconnectJob?.cancel()
        socket?.close(1000, "remote closed")
        socket = null
        _connection.value = Connection(Phase.IDLE, _connection.value.deviceName)
    }

    /** Sends a command; returns false when the socket is not connected. */
    fun send(action: RemoteAction, channelId: String? = null): Boolean {
        val ws = socket ?: return false
        if (_connection.value.phase != Phase.CONNECTED) return false
        return ws.send(Messages.command(action, channelId))
    }

    private fun open() {
        val target = target ?: return
        val url = "ws://${target.host}:${target.port}${ZamanProtocol.PATH_CONTROL}"
        _connection.value = _connection.value.copy(
            phase = if (attempts == 0) Phase.CONNECTING else Phase.RECONNECTING,
            message = null
        )
        val request = Request.Builder().url(url).build()
        socket?.cancel()
        socket = http.newWebSocket(request, listener)
    }

    private val listener = object : WebSocketListener() {
        override fun onOpen(webSocket: WebSocket, response: Response) {
            Log.i(TAG, "socket open")
            val target = target ?: return
            if (target.token != null) {
                webSocket.send(Messages.auth(target.token))
            } else if (target.pin != null) {
                webSocket.send(Messages.pair(target.pin, android.os.Build.MODEL ?: "Android phone"))
            }
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            val json = runCatching { JSONObject(text) }.getOrNull() ?: return
            when (json.optString("type")) {
                "hello" -> {
                    val name = json.optString("device", "Zaman TV")
                    _connection.value = _connection.value.copy(deviceName = name)
                }

                "paired" -> {
                    attempts = 0
                    val token = json.optString("token")
                    val name = json.optString("device", "Zaman TV")
                    if (token.isNotBlank()) {
                        onTokenIssued?.invoke(token, name)
                        target = target?.copy(token = token, pin = null)
                    }
                    onTvName?.invoke(name)
                    _connection.value = Connection(Phase.CONNECTED, name, null)
                    _tvState.value = json.optJSONObject("state")?.let(TvSnapshot::fromJson) ?: TvSnapshot.OFF
                    _channels.value = ChannelInfo.listFromJson(json.optJSONArray("channels"))
                }

                "state" -> _tvState.value = TvSnapshot.fromJson(json)
                "channels" -> _channels.value = ChannelInfo.listFromJson(json.optJSONArray("channels"))

                "error" -> {
                    val code = json.optString("code")
                    val message = when (code) {
                        "bad_pin" -> "Wrong or expired pairing code. Check the PIN on the TV."
                        "unauthorized" -> "This TV no longer recognises this phone. Pair again with the PIN."
                        "rate_limited" -> "Too many attempts. Wait a minute and try again."
                        else -> json.optString("message", "The TV refused the connection.")
                    }
                    manualClose = true
                    _connection.value = Connection(
                        phase = Phase.FAILED,
                        deviceName = _connection.value.deviceName,
                        message = message,
                        errorCode = code
                    )
                    webSocket.close(1000, code)
                }
            }
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            Log.w(TAG, "socket failure: ${t.message}")
            if (manualClose) return
            scheduleReconnect(t.message ?: "Connection lost")
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (manualClose) return
            scheduleReconnect("Connection closed")
        }
    }

    private fun scheduleReconnect(reason: String) {
        val target = target ?: return
        if (target.token == null) {
            _connection.value = Connection(
                phase = Phase.FAILED,
                deviceName = _connection.value.deviceName,
                message = "Could not reach the TV. Keep the TV on and on the same Wi-Fi.",
                errorCode = "unreachable"
            )
            return
        }
        reconnectJob?.cancel()
        attempts++
        _connection.value = Connection(Phase.RECONNECTING, _connection.value.deviceName, reason)
        reconnectJob = scope.launch {
            val wait = min(15_000L, 1_000L * (1 shl min(attempts, 4)))
            delay(wait)
            if (!manualClose) open()
        }
    }

    /**
     * Drops the current attempt without touching the saved pairing. Used when the
     * phone is trying several televisions found on the network in turn.
     */
    fun cancelAttempt() {
        manualClose = true
        reconnectJob?.cancel()
        socket?.cancel()
        socket = null
        target = null
        _connection.value = Connection(Phase.IDLE, _connection.value.deviceName)
    }

    fun release() {
        manualClose = true
        reconnectJob?.cancel()
        socket?.close(1000, "app closed")
        socket = null
    }

    private companion object {
        const val TAG = "RemoteClient"
    }
}
