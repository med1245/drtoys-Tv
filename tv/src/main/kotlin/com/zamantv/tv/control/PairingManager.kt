package com.zamantv.tv.control

import com.zamantv.shared.ZamanProtocol
import com.zamantv.tv.data.TvPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.security.SecureRandom

/**
 * Owns the short-lived pairing PIN and the long-lived device tokens.
 *
 * - PIN: 6 digits, rotates every [ZamanProtocol.PIN_LIFETIME_MS] and after each
 *   successful pairing. Shown on the TV and embedded in the QR code.
 * - Token: 32 random bytes, stored on the TV and on the paired phone so a phone
 *   can reconnect without a PIN until the user unpairs the TV.
 */
class PairingManager(
    private val prefs: TvPrefs,
    private val scope: CoroutineScope
) {
    private val random = SecureRandom()

    private val _pin = MutableStateFlow(generatePin())
    val pin: StateFlow<String> = _pin.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<String>>(emptyList())
    val pairedDevices: StateFlow<List<String>> = _pairedDevices.asStateFlow()

    // Accessed from several socket threads: use thread-safe collections.
    private val tokens = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val failures = java.util.concurrent.ConcurrentHashMap<String, MutableList<Long>>()

    fun start() {
        scope.launch {
            prefs.pairedTokens().forEach { entry ->
                val token = entry.substringBefore('|')
                val device = entry.substringAfter('|', "Phone")
                if (token.isNotBlank()) tokens[token] = device
            }
            publishDevices()
        }
        scope.launch {
            while (isActive) {
                delay(ZamanProtocol.PIN_LIFETIME_MS)
                rotatePin()
            }
        }
    }

    fun rotatePin() {
        _pin.value = generatePin()
        failures.clear()
    }

    /** Returns the issued token when [pin] is valid and the caller is not rate limited. */
    fun pair(pin: String, deviceName: String, clientIp: String): PairResult {
        val now = System.currentTimeMillis()
        val recent = failures.getOrPut(clientIp) { java.util.Collections.synchronizedList(mutableListOf()) }
        synchronized(recent) {
            recent.removeAll { now - it > 60_000 }
            if (recent.size >= ZamanProtocol.MAX_PIN_ATTEMPTS) {
                return PairResult.TooManyAttempts
            }
            if (pin.trim() != _pin.value) {
                recent += now
                return PairResult.BadPin
            }
        }
        val token = ByteArray(32).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        val name = deviceName.ifBlank { "Phone" }.take(48)
        tokens[token] = name
        failures.remove(clientIp)
        scope.launch { prefs.rememberToken(token, name) }
        rotatePin()
        publishDevices()
        return PairResult.Success(token)
    }

    fun isAuthorized(token: String?): Boolean = token != null && tokens.containsKey(token)

    fun unpairAll() {
        tokens.clear()
        scope.launch { prefs.forgetAllTokens() }
        rotatePin()
        publishDevices()
    }

    private fun publishDevices() {
        _pairedDevices.value = tokens.values.distinct()
    }

    private fun generatePin(): String = (100000 + random.nextInt(900000)).toString()

    sealed interface PairResult {
        data class Success(val token: String) : PairResult
        data object BadPin : PairResult
        data object TooManyAttempts : PairResult
    }
}
