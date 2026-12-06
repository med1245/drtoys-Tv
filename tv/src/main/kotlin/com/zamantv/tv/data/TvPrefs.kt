package com.zamantv.tv.data

import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tvDataStore by preferencesDataStore(name = "zaman_tv_prefs")

/** Small, typed wrapper over DataStore for everything the TV remembers. */
class TvPrefs(private val context: Context) {

    private object Keys {
        val VOLUME = floatPreferencesKey("volume")
        val MUTED = booleanPreferencesKey("muted")
        val LAST_CHANNEL = stringPreferencesKey("last_channel")
        val FAVORITES = stringSetPreferencesKey("favorites")
        val RECENTS = stringPreferencesKey("recents")
        val CRT = booleanPreferencesKey("crt_effects")
        val BOOT = booleanPreferencesKey("boot_animation")
        val SLEEP_MINUTES = intPreferencesKey("sleep_minutes")
        val CATALOG_URL = stringPreferencesKey("catalog_url")
        val PAIR_TOKENS = stringSetPreferencesKey("pair_tokens")
        val VIEW_MODE = stringPreferencesKey("view_mode")
    }

    val volume: Flow<Float> = context.tvDataStore.data.map { it[Keys.VOLUME] ?: 0.7f }
    val muted: Flow<Boolean> = context.tvDataStore.data.map { it[Keys.MUTED] ?: false }
    val lastChannelId: Flow<String?> = context.tvDataStore.data.map { it[Keys.LAST_CHANNEL] }
    val favorites: Flow<Set<String>> = context.tvDataStore.data.map { it[Keys.FAVORITES] ?: emptySet() }
    val recents: Flow<List<String>> = context.tvDataStore.data.map {
        (it[Keys.RECENTS] ?: "").split(',').filter(String::isNotBlank)
    }
    val crtEffects: Flow<Boolean> = context.tvDataStore.data.map { it[Keys.CRT] ?: true }
    val bootAnimation: Flow<Boolean> = context.tvDataStore.data.map { it[Keys.BOOT] ?: true }
    val sleepMinutes: Flow<Int> = context.tvDataStore.data.map { it[Keys.SLEEP_MINUTES] ?: 0 }
    val catalogUrl: Flow<String> = context.tvDataStore.data.map { it[Keys.CATALOG_URL] ?: "" }
    val viewMode: Flow<String> = context.tvDataStore.data.map { it[Keys.VIEW_MODE] ?: "original" }

    suspend fun setVolume(value: Float) = edit { it[Keys.VOLUME] = value.coerceIn(0f, 1f) }
    suspend fun setMuted(value: Boolean) = edit { it[Keys.MUTED] = value }
    suspend fun setLastChannel(id: String) = edit { it[Keys.LAST_CHANNEL] = id }
    suspend fun setCrtEffects(value: Boolean) = edit { it[Keys.CRT] = value }
    suspend fun setBootAnimation(value: Boolean) = edit { it[Keys.BOOT] = value }
    suspend fun setSleepMinutes(value: Int) = edit { it[Keys.SLEEP_MINUTES] = value.coerceAtLeast(0) }
    suspend fun setCatalogUrl(value: String) = edit { it[Keys.CATALOG_URL] = value.trim() }
    suspend fun setViewMode(value: String) = edit { it[Keys.VIEW_MODE] = value.trim() }

    suspend fun toggleFavorite(id: String) = edit { prefs ->
        val current = prefs[Keys.FAVORITES]?.toMutableSet() ?: mutableSetOf()
        if (!current.add(id)) current.remove(id)
        prefs[Keys.FAVORITES] = current
    }

    suspend fun pushRecent(id: String) = edit { prefs ->
        val list = (prefs[Keys.RECENTS] ?: "").split(',')
            .filter { it.isNotBlank() && it != id }
            .toMutableList()
        list.add(0, id)
        prefs[Keys.RECENTS] = list.take(6).joinToString(",")
    }

    suspend fun rememberToken(token: String, device: String) = edit { prefs ->
        val tokens = prefs[Keys.PAIR_TOKENS]?.toMutableSet() ?: mutableSetOf()
        tokens.removeAll { it.substringAfter('|', "") == device }
        tokens += "$token|$device"
        prefs[Keys.PAIR_TOKENS] = tokens
    }

    suspend fun forgetAllTokens() = edit { it.remove(Keys.PAIR_TOKENS) }

    suspend fun pairedTokens(): List<String> = context.tvDataStore.data.first()[Keys.PAIR_TOKENS]?.toList() ?: emptyList()

    suspend fun deviceName(): String = "Zaman TV · ${Build.MODEL ?: "Living Room"}"

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.tvDataStore.edit { block(it) }
    }
}
