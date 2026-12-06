package com.zamantv.tv.player

import android.content.Context
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.zamantv.tv.data.Channel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerState(
    val channelId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val error: String? = null,
    val noSource: Boolean = false,
    val retrying: Boolean = false
)

/**
 * Thin, lifecycle-aware wrapper around one ExoPlayer instance.
 *
 * Responsibilities:
 *  - owns the single player used by the whole TV app (fast channel switching),
 *  - retries transient stream failures with backoff before surfacing an error,
 *  - distinguishes "no authorized source configured" from a real playback error.
 */
class PlayerEngine(context: Context) {

    val player: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        playWhenReady = true
        repeatMode = Player.REPEAT_MODE_OFF
    }

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var retryJob: Job? = null
    private var currentChannel: Channel? = null
    private var retryCount = 0

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    isPlaying = playbackState == Player.STATE_READY && player.isPlaying,
                    error = if (playbackState == Player.STATE_READY) null else it.error,
                    retrying = playbackState == Player.STATE_BUFFERING && it.retrying
                )
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlayerError(error: PlaybackException) {
            Log.w(TAG, "Playback error for ${currentChannel?.id}", error)
            scheduleRetry(error)
        }
    }

    init {
        player.addListener(listener)
    }

    /** Tunes to [channel] with the current audio level applied immediately. */
    fun play(channel: Channel, volume: Float, muted: Boolean) {
        currentChannel = channel
        retryJob?.cancel()
        retryCount = 0
        player.volume = if (muted) 0f else volume

        val uri = channel.streamUri
        if (!channel.isAvailable || uri.isNullOrBlank()) {
            player.stop()
            player.clearMediaItems()
            _state.value = PlayerState(
                channelId = channel.id,
                noSource = true,
                error = null
            )
            return
        }

        _state.value = PlayerState(channelId = channel.id, isBuffering = true)
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.playWhenReady = true
    }

    /** User-initiated retry from the error screen. */
    fun retry() {
        val channel = currentChannel ?: return
        retryCount = 0
        play(channel, volume = lastVolume, muted = lastMuted)
    }

    fun togglePlayPause() {
        if (_state.value.noSource) return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun pause() = player.pause()

    fun setVolume(volume: Float, muted: Boolean) {
        lastVolume = volume
        lastMuted = muted
        player.volume = if (muted) 0f else volume
    }

    fun release() {
        retryJob?.cancel()
        scope.cancel()
        player.removeListener(listener)
        player.release()
    }

    private fun scheduleRetry(error: PlaybackException) {
        if (retryCount >= MAX_RETRIES) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    retrying = false,
                    error = friendlyMessage(error)
                )
            }
            return
        }
        retryCount++
        val wait = 1_500L * retryCount
        _state.update { it.copy(isBuffering = true, retrying = true, error = null) }
        retryJob?.cancel()
        retryJob = scope.launch {
            delay(wait)
            val channel = currentChannel ?: return@launch
            player.setMediaItem(MediaItem.fromUri(channel.streamUri!!))
            player.prepare()
            player.playWhenReady = true
        }
    }

    private fun friendlyMessage(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED ->
            "The channel signal dropped. Check the TV's network connection."
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
            "The source refused the stream. It may have moved or need authorization."
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED ->
            "This stream format could not be read. Check the channel's playback type."
        else -> "This channel is off air right now."
    }

    private var lastVolume = 0.7f
    private var lastMuted = false

    private companion object {
        const val TAG = "PlayerEngine"
        const val MAX_RETRIES = 3
    }
}
