package com.zamantv.remote.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.remoteDataStore by preferencesDataStore(name = "zaman_remote_prefs")

data class SavedTv(val host: String, val port: Int, val token: String, val name: String)

/** Remembers the one TV this phone is paired with, so reconnect is one tap. */
class RemotePrefs(private val context: Context) {

    private object Keys {
        val HOST = stringPreferencesKey("host")
        val PORT = intPreferencesKey("port")
        val TOKEN = stringPreferencesKey("token")
        val NAME = stringPreferencesKey("name")
    }

    val savedTv: Flow<SavedTv?> = context.remoteDataStore.data.map { prefs ->
        val host = prefs[Keys.HOST] ?: return@map null
        val token = prefs[Keys.TOKEN] ?: return@map null
        SavedTv(
            host = host,
            port = prefs[Keys.PORT] ?: 8765,
            token = token,
            name = prefs[Keys.NAME] ?: "Zaman TV"
        )
    }

    suspend fun save(host: String, port: Int, token: String, name: String) {
        context.remoteDataStore.edit {
            it[Keys.HOST] = host
            it[Keys.PORT] = port
            it[Keys.TOKEN] = token
            it[Keys.NAME] = name
        }
    }

    suspend fun updateToken(token: String) {
        context.remoteDataStore.edit { it[Keys.TOKEN] = token }
    }

    suspend fun forget() {
        context.remoteDataStore.edit { it.clear() }
    }

    suspend fun current(): SavedTv? = savedTv.first()
}
