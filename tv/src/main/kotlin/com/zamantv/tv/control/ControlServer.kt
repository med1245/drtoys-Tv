package com.zamantv.tv.control

import android.util.Log
import com.zamantv.shared.ChannelInfo
import com.zamantv.shared.Messages
import com.zamantv.shared.RemoteAction
import com.zamantv.shared.TvSnapshot
import com.zamantv.shared.ZamanProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

data class RemoteCommand(val action: RemoteAction, val channelId: String? = null)

/**
 * The television's local control server.
 *
 * HTTP is used for discovery (`/zaman/info`, `/zaman/channels`) and the WebSocket
 * on `/zaman/control` carries commands and state. Access is restricted to
 * private LAN addresses before any request is processed, so the server is not
 * reachable from the public internet even if a router forwards the port.
 */
class ControlServer(
    private val deviceName: String,
    private val pairing: PairingManager,
    private val scope: CoroutineScope,
    private val channelsProvider: () -> List<ChannelInfo>
) {
    private data class AuthorizedClient(val ws: WsConnection, val ip: String, val token: String)

    private val clients = CopyOnWriteArrayList<AuthorizedClient>()
    private val _connectedPhones = MutableStateFlow(0)
    val connectedPhones: StateFlow<Int> = _connectedPhones.asStateFlow()

    private val _commands = MutableSharedFlow<RemoteCommand>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val commands: SharedFlow<RemoteCommand> = _commands.asSharedFlow()

    @Volatile
    private var snapshot: TvSnapshot = TvSnapshot.OFF

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    var boundPort: Int = ZamanProtocol.DEFAULT_PORT
        private set

    fun start(preferredPort: Int = ZamanProtocol.DEFAULT_PORT): Boolean {
        if (serverSocket != null) return true
        for (candidate in preferredPort until preferredPort + 10) {
            try {
                val socket = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(candidate))
                }
                serverSocket = socket
                boundPort = candidate
                scope.launch(Dispatchers.IO) { acceptLoop(socket) }
                Log.i(TAG, "Control server listening on 0.0.0.0:$candidate")
                return true
            } catch (io: IOException) {
                Log.w(TAG, "Port $candidate unavailable: ${io.message}")
            }
        }
        return false
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        clients.toList().forEach { it.ws.close() }
        clients.clear()
        _connectedPhones.value = 0
    }

    fun publish(state: TvSnapshot) {
        snapshot = state
        val payload = state.toJson().toString()
        clients.toList().forEach { it.ws.sendText(payload) }
    }

    fun publishChannels() {
        val payload = JSONObject()
            .put("type", "channels")
            .put("channels", ChannelInfo.listToJson(channelsProvider()))
            .toString()
        clients.toList().forEach { it.ws.sendText(payload) }
    }

    private suspend fun acceptLoop(socket: ServerSocket) {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (io: IOException) {
                if (!socket.isClosed) Log.w(TAG, "accept failed: ${io.message}")
                break
            }
            scope.launch(Dispatchers.IO) { handle(client) }
        }
    }

    private fun handle(socket: Socket) {
        try {
            socket.soTimeout = 30_000
            socket.tcpNoDelay = true
            val remote = socket.inetAddress

            // LAN-only enforcement. Link-local, loopback, RFC1918 and IPv6 ULA.
            val privatePeer = remote.isSiteLocalAddress || remote.isLoopbackAddress || remote.isLinkLocalAddress
            if (!privatePeer) {
                writeHttp(socket.getOutputStream(), 403, "Forbidden", "{\"error\":\"lan_only\"}")
                socket.close()
                return
            }

            val head = readHttpHead(socket.getInputStream()) ?: run {
                socket.close()
                return
            }
            val path = head.first.split(' ').getOrNull(1)?.substringBefore('?') ?: "/"
            val webSocketKey = head.second["sec-websocket-key"]

            when {
                path == ZamanProtocol.PATH_CONTROL && webSocketKey != null ->
                    serveWebSocket(socket, remote.hostAddress ?: "unknown", webSocketKey)

                path == ZamanProtocol.PATH_INFO ->
                    writeHttp(socket.getOutputStream(), 200, "OK", infoJson())

                path == ZamanProtocol.PATH_CHANNELS ->
                    writeHttp(
                        socket.getOutputStream(),
                        200,
                        "OK",
                        JSONObject()
                            .put("channels", ChannelInfo.listToJson(channelsProvider()))
                            .toString()
                    )

                else -> writeHttp(socket.getOutputStream(), 404, "Not Found", "{\"error\":\"not_found\"}")
            }
        } catch (io: IOException) {
            Log.d(TAG, "client closed: ${io.message}")
        } catch (t: Throwable) {
            Log.e(TAG, "client failure", t)
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun serveWebSocket(socket: Socket, ip: String, webSocketKey: String) {
        val ws = WsConnection(socket)
        ws.handshake(webSocketKey)
        socket.soTimeout = 90_000
        ws.sendText(Messages.hello(deviceName))

        var authorized: AuthorizedClient? = null
        var commandWindowStart = System.currentTimeMillis()
        var commandCount = 0

        try {
            while (ws.isOpen) {
                val text = ws.readText() ?: break
                val json = runCatching { JSONObject(text) }.getOrNull() ?: continue
                when (json.optString("type")) {
                    "pair" -> {
                        val result = pairing.pair(
                            pin = json.optString("pin"),
                            deviceName = json.optString("device", "Phone"),
                            clientIp = ip
                        )
                        when (result) {
                            is PairingManager.PairResult.Success -> {
                                val client = AuthorizedClient(ws, ip, result.token)
                                authorized = client
                                clients.removeAll { it.ws === ws }
                                clients.add(client)
                                _connectedPhones.value = clients.size
                                ws.sendText(
                                    Messages.paired(
                                        token = result.token,
                                        deviceName = deviceName,
                                        snapshot = snapshot,
                                        channels = channelsProvider()
                                    )
                                )
                            }
                            PairingManager.PairResult.BadPin ->
                                ws.sendText(Messages.error("bad_pin", "That pairing code is incorrect or has expired."))
                            PairingManager.PairResult.TooManyAttempts -> {
                                ws.sendText(Messages.error("rate_limited", "Too many attempts. Wait a minute."))
                                ws.close()
                            }
                        }
                    }

                    "auth" -> {
                        val token = json.optString("token")
                        if (pairing.isAuthorized(token)) {
                            val client = AuthorizedClient(ws, ip, token)
                            authorized = client
                            clients.removeAll { it.ws === ws }
                            clients.add(client)
                            _connectedPhones.value = clients.size
                            ws.sendText(
                                Messages.paired(
                                    token = token,
                                    deviceName = deviceName,
                                    snapshot = snapshot,
                                    channels = channelsProvider()
                                )
                            )
                        } else {
                            ws.sendText(Messages.error("unauthorized", "This phone is no longer paired."))
                            ws.close()
                        }
                    }

                    "command" -> {
                        val client = authorized
                        if (client == null) {
                            ws.sendText(Messages.error("unauthorized", "Pair with the TV first."))
                            continue
                        }
                        val now = System.currentTimeMillis()
                        if (now - commandWindowStart > 1000) {
                            commandWindowStart = now
                            commandCount = 0
                        }
                        if (++commandCount > 30) continue
                        val action = RemoteAction.fromWire(json.optString("action")) ?: continue
                        val channelId = json.optString("channelId").takeIf { it.isNotBlank() }
                        _commands.tryEmit(RemoteCommand(action, channelId))
                    }

                    "ping" -> ws.sendText(Messages.pong())
                    "pong" -> Unit
                }
            }
        } finally {
            clients.removeAll { it.ws === ws }
            _connectedPhones.value = clients.size
            ws.close()
        }
    }

    private fun infoJson(): String = JSONObject()
        .put("app", "ZamanTV")
        .put("protocol", ZamanProtocol.VERSION)
        .put("device", deviceName)
        .put("port", boundPort)
        .put("pairing", true)
        .put("pairedDevices", pairing.pairedDevices.value.size)
        .put("requiresPin", true)
        .toString()

    private fun readHttpHead(input: InputStream): Pair<String, Map<String, String>>? {
        val bytes = StringBuilder()
        var state = 0
        while (bytes.length < 16 * 1024) {
            val byte = input.read()
            if (byte < 0) return null
            val char = byte.toChar()
            bytes.append(char)
            state = when {
                (state == 0 || state == 2) && char == '\r' -> state + 1
                (state == 1 || state == 3) && char == '\n' -> state + 1
                else -> 0
            }
            if (state == 4) break
        }
        val lines = bytes.split("\r\n")
        if (lines.isEmpty() || lines[0].isBlank()) return null
        val headers = mutableMapOf<String, String>()
        lines.drop(1).forEach { line ->
            val colon = line.indexOf(':')
            if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
        return lines[0] to headers
    }

    private fun writeHttp(out: OutputStream, code: Int, reason: String, body: String) {
        val payload = body.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 ").append(code).append(' ').append(reason).append("\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ").append(payload.size).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n")
            append("\r\n")
        }
        runCatching {
            out.write(header.toByteArray(Charsets.US_ASCII))
            out.write(payload)
            out.flush()
        }
    }

    private companion object {
        const val TAG = "ControlServer"
    }
}
