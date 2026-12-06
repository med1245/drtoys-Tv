package com.zamantv.shared

import org.json.JSONArray
import org.json.JSONObject

/**
 * Wire protocol shared by Zaman TV (host) and Zaman Remote (controller).
 *
 * Transport: a local-network WebSocket hosted by the TV on [DEFAULT_PORT].
 * Text frames only, JSON payloads. See docs/PROTOCOL.md for the full contract.
 */
object ZamanProtocol {
    const val VERSION = 1
    const val DEFAULT_PORT = 8765
    const val SERVICE_TYPE = "_zamanremote._tcp."
    const val SERVICE_NAME = "ZamanTV"

    const val PATH_INFO = "/zaman/info"
    const val PATH_CHANNELS = "/zaman/channels"
    const val PATH_CONTROL = "/zaman/control"

    const val MAX_PIN_ATTEMPTS = 5
    const val PIN_LIFETIME_MS = 5 * 60 * 1000L
}

/** Every action the phone can ask the television to perform. */
enum class RemoteAction(val wire: String) {
    UP("up"),
    DOWN("down"),
    LEFT("left"),
    RIGHT("right"),
    SELECT("select"),
    BACK("back"),
    HOME("home"),
    PLAY_PAUSE("playPause"),
    CHANNEL_NEXT("channelNext"),
    CHANNEL_PREV("channelPrev"),
    VOLUME_UP("volumeUp"),
    VOLUME_DOWN("volumeDown"),
    MUTE("mute"),
    FULLSCREEN("fullscreen"),
    POWER("power"),
    SET_CHANNEL("setChannel"),
    OPEN_GUIDE("openGuide"),
    OPEN_PAIRING("openPairing");

    companion object {
        fun fromWire(value: String?): RemoteAction? =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) }
    }
}

/** Channel shape shared with the phone so it can render the channel picker. */
data class ChannelInfo(
    val id: String,
    val name: String,
    val logoText: String,
    val category: String,
    val accent: String,
    val available: Boolean
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("logoText", logoText)
        .put("category", category)
        .put("accent", accent)
        .put("available", available)

    companion object {
        fun fromJson(json: JSONObject): ChannelInfo = ChannelInfo(
            id = json.optString("id"),
            name = json.optString("name"),
            logoText = json.optString("logoText", json.optString("name").take(2)),
            category = json.optString("category", "General"),
            accent = json.optString("accent", "#F2B24B"),
            available = json.optBoolean("available", false)
        )

        fun listToJson(channels: List<ChannelInfo>): JSONArray {
            val array = JSONArray()
            channels.forEach { array.put(it.toJson()) }
            return array
        }

        fun listFromJson(array: JSONArray?): List<ChannelInfo> {
            if (array == null) return emptyList()
            return (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let(::fromJson)
            }
        }
    }
}

/** Television state broadcast to every paired phone. */
data class TvSnapshot(
    val powerOn: Boolean,
    val channelId: String?,
    val channelName: String,
    val volume: Float,
    val muted: Boolean,
    val playing: Boolean,
    val fullscreen: Boolean,
    val error: String? = null
) {
    fun toJson(): JSONObject = JSONObject()
        .put("type", "state")
        .put("powerOn", powerOn)
        .put("channelId", channelId ?: JSONObject.NULL)
        .put("channelName", channelName)
        .put("volume", volume.coerceIn(0f, 1f).toDouble())
        .put("muted", muted)
        .put("playing", playing)
        .put("fullscreen", fullscreen)
        .put("error", error ?: JSONObject.NULL)

    companion object {
        val OFF = TvSnapshot(
            powerOn = false,
            channelId = null,
            channelName = "",
            volume = 0.7f,
            muted = false,
            playing = false,
            fullscreen = false
        )

        fun fromJson(json: JSONObject): TvSnapshot = TvSnapshot(
            powerOn = json.optBoolean("powerOn", false),
            channelId = json.optString("channelId").takeIf { it.isNotEmpty() && it != "null" },
            channelName = json.optString("channelName"),
            volume = json.optDouble("volume", 0.7).toFloat(),
            muted = json.optBoolean("muted", false),
            playing = json.optBoolean("playing", false),
            fullscreen = json.optBoolean("fullscreen", false),
            error = json.optString("error").takeIf { it.isNotEmpty() && it != "null" }
        )
    }
}

/** JSON message builders. Kept tiny on purpose: no serialization dependency. */
object Messages {
    fun hello(deviceName: String): String = JSONObject()
        .put("type", "hello")
        .put("device", deviceName)
        .put("protocol", ZamanProtocol.VERSION)
        .put("requiresPair", true)
        .toString()

    fun pair(pin: String, deviceName: String): String = JSONObject()
        .put("type", "pair")
        .put("pin", pin)
        .put("device", deviceName)
        .toString()

    fun auth(token: String): String = JSONObject()
        .put("type", "auth")
        .put("token", token)
        .toString()

    fun paired(token: String, deviceName: String, snapshot: TvSnapshot, channels: List<ChannelInfo>): String =
        JSONObject()
            .put("type", "paired")
            .put("token", token)
            .put("device", deviceName)
            .put("state", snapshot.toJson())
            .put("channels", ChannelInfo.listToJson(channels))
            .toString()

    fun error(code: String, message: String): String = JSONObject()
        .put("type", "error")
        .put("code", code)
        .put("message", message)
        .toString()

    fun command(action: RemoteAction, channelId: String? = null): String {
        val json = JSONObject()
            .put("type", "command")
            .put("action", action.wire)
        if (channelId != null) json.put("channelId", channelId)
        return json.toString()
    }

    fun pong(): String = JSONObject().put("type", "pong").toString()
}
