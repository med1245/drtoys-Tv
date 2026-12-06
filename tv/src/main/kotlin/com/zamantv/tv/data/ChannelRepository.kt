package com.zamantv.tv.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Loads the channel line-up from the bundled JSON catalogue, then optionally
 * layers an authorized remote catalogue (configured in Settings) on top.
 *
 * A remote catalogue may add channels or override fields such as `streamUri`
 * for an existing channel id. Invalid catalogues are rejected wholesale so a
 * bad URL can never break the TV experience.
 */
class ChannelRepository(private val context: Context) {

    private val cacheFile = File(context.filesDir, "catalog_cache.json")

    suspend fun bundledChannels(): List<Channel> = withContext(Dispatchers.IO) {
        runCatching {
            val text = context.assets.open("channels.json").bufferedReader().use { it.readText() }
            Channel.listFromJson(JSONObject(text))
        }.getOrElse {
            Log.e(TAG, "Bundled channel catalogue failed to parse", it)
            emptyList()
        }
    }

    /** Bundled channels merged with the last successfully fetched remote catalogue. */
    suspend fun load(): List<Channel> = withContext(Dispatchers.IO) {
        val bundled = bundledChannels()
        val cached = runCatching {
            if (!cacheFile.exists()) null else Channel.listFromJson(JSONObject(cacheFile.readText()))
        }.getOrNull().orEmpty()
        merge(bundled, cached)
    }

    suspend fun refreshCatalog(url: String): Result<Int> = withContext(Dispatchers.IO) {
        if (url.isBlank()) {
            if (cacheFile.exists()) cacheFile.delete()
            return@withContext Result.success(0)
        }
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
            }
            try {
                if (connection.responseCode !in 200..299) {
                    error("HTTP ${connection.responseCode}")
                }
                val text = connection.inputStream.bufferedReader().use { reader ->
                    val builder = StringBuilder()
                    val buffer = CharArray(8 * 1024)
                    while (true) {
                        val read = reader.read(buffer)
                        if (read < 0) break
                        builder.append(buffer, 0, read)
                        if (builder.length > 512 * 1024) error("Catalogue too large")
                    }
                    builder.toString()
                }
                val channels = Channel.listFromJson(JSONObject(text))
                require(channels.isNotEmpty()) { "Catalogue contains no channels" }
                cacheFile.writeText(text)
                channels.size
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun merge(bundled: List<Channel>, remote: List<Channel>): List<Channel> {
        if (remote.isEmpty()) return bundled
        val byId = LinkedHashMap<String, Channel>()
        bundled.forEach { byId[it.id] = it }
        remote.forEach { channel ->
            val existing = byId[channel.id]
            byId[channel.id] = if (existing == null) channel else existing.copy(
                name = channel.name.ifBlank { existing.name },
                nameAr = channel.nameAr.ifBlank { existing.nameAr },
                logoText = channel.logoText.ifBlank { existing.logoText },
                category = channel.category.ifBlank { existing.category },
                description = channel.description.ifBlank { existing.description },
                accent = channel.accent.ifBlank { existing.accent },
                streamUri = channel.streamUri ?: existing.streamUri,
                playback = if (channel.playback == PlaybackType.AUTO) existing.playback else channel.playback,
                demo = channel.demo || existing.demo
            )
        }
        return byId.values.toList()
    }

    private companion object {
        const val TAG = "ChannelRepository"
    }
}
