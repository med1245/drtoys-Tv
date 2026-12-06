package com.zamantv.tv.control

import android.util.Log
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.IOException
import java.net.Socket
import java.security.MessageDigest

/**
 * Minimal RFC 6455 server-side WebSocket implementation.
 *
 * A dedicated server dependency (Netty/Ktor) would add several megabytes to the
 * TV APK for no benefit: the protocol surface used here is text frames, ping,
 * pong and close. Client frames must be masked, server frames must not be.
 */
internal class WsConnection(private val socket: Socket) {

    private val input = BufferedInputStream(socket.getInputStream())
    private val output = BufferedOutputStream(socket.getOutputStream())

    var isOpen: Boolean = true
        private set

    fun handshake(secWebSocketKey: String): Boolean {
        val accept = MessageDigest.getInstance("SHA-1")
            .digest((secWebSocketKey + GUID).toByteArray(Charsets.US_ASCII))
        // android.util.Base64 keeps this working on API 23 (java.util.Base64 is API 26+).
        val encoded = android.util.Base64.encodeToString(accept, android.util.Base64.NO_WRAP)
        val response = buildString {
            append("HTTP/1.1 101 Switching Protocols\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Accept: ").append(encoded).append("\r\n")
            append("\r\n")
        }
        output.write(response.toByteArray(Charsets.US_ASCII))
        output.flush()
        return true
    }

    /** Reads the next text payload, or null when the peer closed the connection. */
    fun readText(): String? {
        val fragments = StringBuilder()
        try {
            while (true) {
                val first = input.read()
                if (first < 0) return null
                val second = input.read()
                if (second < 0) return null

                val fin = first and 0x80 != 0
                val opcode = first and 0x0F
                val masked = second and 0x80 != 0
                var length = (second and 0x7F).toLong()

                if (length == 126L) {
                    length = ((input.read() shl 8) or input.read()).toLong()
                } else if (length == 127L) {
                    length = 0
                    repeat(8) { length = (length shl 8) or input.read().toLong() }
                }
                if (length < 0 || length > MAX_FRAME_BYTES) {
                    close()
                    return null
                }

                val maskKey = if (masked) ByteArray(4).also { input.readFully(it) } else null
                val payload = ByteArray(length.toInt()).also { input.readFully(it) }
                if (maskKey != null) {
                    for (index in payload.indices) {
                        payload[index] = (payload[index].toInt() xor maskKey[index % 4].toInt()).toByte()
                    }
                }

                when (opcode) {
                    OP_TEXT -> {
                        fragments.append(String(payload, Charsets.UTF_8))
                        if (fin) return fragments.toString()
                    }
                    OP_CONTINUATION -> {
                        fragments.append(String(payload, Charsets.UTF_8))
                        if (fin) return fragments.toString()
                    }
                    OP_PING -> sendFrame(OP_PONG, payload)
                    OP_PONG -> Unit
                    OP_CLOSE -> {
                        close()
                        return null
                    }
                    else -> Unit
                }
            }
        } catch (io: IOException) {
            isOpen = false
            return null
        }
    }

    @Synchronized
    fun sendText(text: String) {
        if (!isOpen) return
        try {
            sendFrame(OP_TEXT, text.toByteArray(Charsets.UTF_8))
        } catch (io: IOException) {
            Log.d(TAG, "send failed: ${io.message}")
            isOpen = false
        }
    }

    private fun sendFrame(opcode: Int, payload: ByteArray) {
        val header = ArrayList<Byte>(payload.size + 10)
        header.add((0x80 or opcode).toByte())
        when {
            payload.size < 126 -> header.add(payload.size.toByte())
            payload.size <= 0xFFFF -> {
                header.add(126.toByte())
                header.add((payload.size shr 8).toByte())
                header.add(payload.size.toByte())
            }
            else -> {
                header.add(127.toByte())
                for (shift in 56 downTo 0 step 8) header.add((payload.size.toLong() shr shift).toByte())
            }
        }
        output.write(header.toByteArray())
        output.write(payload)
        output.flush()
    }

    fun close() {
        if (!isOpen) return
        isOpen = false
        runCatching { sendFrame(OP_CLOSE, ByteArray(0)) }
        runCatching { socket.close() }
    }

    private fun java.io.InputStream.readFully(buffer: ByteArray) {
        var offset = 0
        while (offset < buffer.size) {
            val read = read(buffer, offset, buffer.size - offset)
            if (read < 0) throw IOException("Stream closed")
            offset += read
        }
    }

    private companion object {
        const val TAG = "ZamanWs"
        const val GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"
        const val OP_CONTINUATION = 0x0
        const val OP_TEXT = 0x1
        const val OP_CLOSE = 0x8
        const val OP_PING = 0x9
        const val OP_PONG = 0xA
        const val MAX_FRAME_BYTES = 256 * 1024
    }
}
