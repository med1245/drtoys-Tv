package com.zamantv.tv.data

import org.json.JSONObject

enum class PlaybackType(val wire: String) {
    AUTO("auto"),
    HLS("hls"),
    DASH("dash"),
    MP4("mp4"),
    NONE("none");

    companion object {
        fun fromWire(value: String?): PlaybackType =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: AUTO
    }
}

/**
 * One television channel. Channels are data, never hardcoded in the UI:
 * they come from assets/channels.json and can be overridden or extended by a
 * remote catalogue configured in Settings.
 */
data class Channel(
    val id: String,
    val name: String,
    val nameAr: String,
    val logoText: String,
    val category: String,
    val description: String,
    val accent: String,
    val streamUri: String?,
    val playback: PlaybackType,
    val demo: Boolean,
    val order: Int,
    val siteOwnedPlayback: Boolean = false
) {
    val isAvailable: Boolean get() = siteOwnedPlayback || !streamUri.isNullOrBlank()

    companion object {
        fun listFromJson(root: JSONObject?): List<Channel> {
            val array = root?.optJSONArray("channels") ?: return emptyList()
            val result = ArrayList<Channel>(array.length())
            for (index in 0 until array.length()) {
                val json = array.optJSONObject(index) ?: continue
                val id = json.optString("id").trim()
                if (id.isEmpty()) continue
                result += Channel(
                    id = id,
                    name = json.optString("name", id),
                    nameAr = json.optString("nameAr", ""),
                    logoText = json.optString("logoText", id.take(2).uppercase()),
                    category = json.optString("category", "General"),
                    description = json.optString("description", ""),
                    accent = json.optString("accent", "#F2B24B"),
                    streamUri = json.optString("streamUri").takeIf { it.isNotBlank() && !it.equals("null") },
                    playback = PlaybackType.fromWire(json.optString("playback")),
                    demo = json.optBoolean("demo", false),
                    order = index
                )
            }
            return result.sortedBy { it.order }
        }
    }
}
