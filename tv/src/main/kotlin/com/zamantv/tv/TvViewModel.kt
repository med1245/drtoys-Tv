package com.zamantv.tv

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.zamantv.shared.ChannelInfo
import com.zamantv.shared.RemoteAction
import com.zamantv.shared.TvSnapshot
import com.zamantv.tv.control.RemoteCommand
import com.zamantv.tv.data.Channel
import com.zamantv.tv.data.ChannelRepository
import com.zamantv.tv.player.PlayerEngine
import com.zamantv.tv.player.PlayerState
import com.zamantv.tv.web.OriginalSiteController
import com.zamantv.tv.web.SiteControl
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TvScreen { PLAYER, GUIDE, SETTINGS }

/**
 * Two viewing experiences, both kept alive:
 *  - [ORIGINAL] loads drtoysjo.com/zamantv in a dedicated fullscreen WebView, with the
 *    site's own player, channels, session and phone pairing. This is the primary mode.
 *  - [NATIVE] is the app's own Media3 player and channel catalogue.
 */
enum class TvMode(val wire: String) {
    ORIGINAL("original"),
    NATIVE("native");

    companion object {
        fun fromWire(value: String?): TvMode =
            entries.firstOrNull { it.wire.equals(value, ignoreCase = true) } ?: ORIGINAL
    }
}

data class TvUiState(
    val screen: TvScreen = TvScreen.PLAYER,
    val viewMode: TvMode = TvMode.ORIGINAL,
    /** False until the saved mode has been read, so the wrong player never flashes on boot. */
    val modeResolved: Boolean = false,
    val showSiteMenu: Boolean = false,
    val showSiteDiagnostics: Boolean = false,
    val powerOn: Boolean = true,
    val sitePlaying: Boolean = true,
    val fullscreen: Boolean = false,
    val volume: Float = 0.7f,
    val muted: Boolean = false,
    val favorites: Set<String> = emptySet(),
    val recents: List<String> = emptyList(),
    val crtEffects: Boolean = true,
    val bootAnimation: Boolean = true,
    val booted: Boolean = false,
    val sleepMinutes: Int = 0,
    val sleepRemainingSec: Int = 0,
    val showPairing: Boolean = false,
    val catalogUrl: String = "",
    val editingCatalog: Boolean = false,
    val message: String? = null
)

class TvViewModel(application: Application) : AndroidViewModel(application) {

    private val hub = (application as ZamanTvApplication).hub
    private val prefs = hub.prefs
    private val repository = ChannelRepository(application)
    val engine = PlayerEngine(application)

    /** Owns the original-site WebView so TV and phone keys reach the site's own controls. */
    val site = OriginalSiteController()

    private val _channels = MutableStateFlow<List<Channel>>(emptyList())
    val channels: StateFlow<List<Channel>> = _channels.asStateFlow()

    private val _current = MutableStateFlow<Channel?>(null)
    val current: StateFlow<Channel?> = _current.asStateFlow()

    private val _ui = MutableStateFlow(TvUiState())
    val ui: StateFlow<TvUiState> = _ui.asStateFlow()

    val playerState: StateFlow<PlayerState> = engine.state

    // Phone-control state, owned by the process-wide ControlHub.
    val pin = hub.pin
    val pairedDevices = hub.pairedDevices
    val connectedPhones = hub.connectedPhones
    val lanAddress = hub.lanAddress
    val serverRunning = hub.serverRunning
    val controlPort: Int get() = hub.port

    private var sleepJob: Job? = null
    private var messageJob: Job? = null

    init {
        viewModelScope.launch {
            var savedMode = TvMode.fromWire(prefs.viewMode.first())
            // Original mode is the default; a TV without an Android WebView package must
            // fall back instead of crashing during the first frame.
            if (savedMode == TvMode.ORIGINAL && !hasWebView(application)) {
                savedMode = TvMode.NATIVE
            }
            _ui.update {
                it.copy(
                    viewMode = savedMode,
                    modeResolved = true,
                    volume = prefs.volume.first(),
                    muted = prefs.muted.first(),
                    crtEffects = prefs.crtEffects.first(),
                    bootAnimation = prefs.bootAnimation.first(),
                    catalogUrl = prefs.catalogUrl.first(),
                    favorites = prefs.favorites.first(),
                    recents = prefs.recents.first()
                )
            }
            engine.setVolume(_ui.value.volume, _ui.value.muted)

            val loaded = repository.load()
            _channels.value = loaded
            hub.setChannels(channelsForMode(loaded, savedMode).map(::toInfo))

            // Restore the last channel so the TV comes back where it was left.
            val lastId = prefs.lastChannelId.first()
            val start = loaded.firstOrNull { it.id == lastId && it.isAvailable }
                ?: loaded.firstOrNull { it.isAvailable }
                ?: loaded.firstOrNull()
            if (savedMode == TvMode.NATIVE) {
                start?.let { tune(it.id, initial = true) }
            } else {
                // The website owns playback in original mode; keep the native player idle.
                _current.value = start
                engine.pause()
            }

            observePreferences()
            observePlayer()
            observeCommands()
            observeSiteState()
            publishLoop()
        }
    }

    private suspend fun observePreferences() {
        launchPrefs()
    }

    private fun launchPrefs() {
        viewModelScope.launch {
            prefs.favorites.collect { favs -> _ui.update { it.copy(favorites = favs) } }
        }
        viewModelScope.launch {
            prefs.recents.collect { recents -> _ui.update { it.copy(recents = recents) } }
        }
    }

    private fun observePlayer() {
        viewModelScope.launch {
            engine.state.collect { /* state is exposed through playerState */ }
        }
    }

    private fun observeCommands() {
        viewModelScope.launch {
            hub.commands.collect { handleCommand(it) }
        }
    }

    private fun observeSiteState() {
        viewModelScope.launch {
            site.activeStationId.collect { id ->
                if (siteActive && id != null) {
                    _channels.value.firstOrNull { it.id == id }?.let { _current.value = it }
                }
            }
        }
    }

    private fun publishLoop() {
        viewModelScope.launch {
            combine(engine.state, _ui, _current) { player, ui, channel ->
                if (ui.viewMode == TvMode.ORIGINAL) {
                    // The site is the source of truth; report a healthy, live television.
                    TvSnapshot(
                        powerOn = ui.powerOn,
                        channelId = channel?.id,
                        channelName = channel?.name ?: "Zaman TV · original site",
                        volume = ui.volume,
                        muted = ui.muted,
                        playing = ui.powerOn && ui.sitePlaying,
                        fullscreen = ui.fullscreen,
                        error = null
                    )
                } else {
                    TvSnapshot(
                        powerOn = ui.powerOn,
                        channelId = channel?.id,
                        channelName = channel?.name ?: "",
                        volume = ui.volume,
                        muted = ui.muted,
                        playing = player.isPlaying,
                        fullscreen = ui.fullscreen,
                        error = when {
                            player.noSource -> "no_source"
                            player.error != null -> "playback"
                            else -> null
                        }
                    )
                }
            }.collect { hub.publish(it) }
        }
    }

    private val siteActive: Boolean get() = _ui.value.viewMode == TvMode.ORIGINAL

    fun tune(channelId: String, initial: Boolean = false) {
        if (siteActive) {
            tuneOriginalSite(channelId)
            return
        }
        val channel = _channels.value.firstOrNull { it.id == channelId } ?: return
        _current.value = channel
        engine.play(channel, _ui.value.volume, _ui.value.muted)
        _ui.update { it.copy(powerOn = true, screen = TvScreen.PLAYER) }
        viewModelScope.launch {
            prefs.setLastChannel(channel.id)
            prefs.pushRecent(channel.id)
        }
        if (!initial && channel.demo) showMessage("${channel.name} · demo signal")
    }

    fun nextChannel() = stepChannel(1)

    fun previousChannel() = stepChannel(-1)

    private fun tuneOriginalSite(channelId: String) {
        val channel = _channels.value.firstOrNull { it.id == channelId } ?: return
        if (channel.id !in WEBSITE_STATION_IDS) {
            showMessage("The original website does not carry ${channel.name}.")
            return
        }
        _current.value = channel
        _ui.update { it.copy(powerOn = true, sitePlaying = true) }
        site.selectStation(channel.id)
        viewModelScope.launch {
            prefs.setLastChannel(channel.id)
            prefs.pushRecent(channel.id)
        }
    }

    private fun stepChannel(direction: Int) {
        if (siteActive) {
            site.click(if (direction > 0) SiteControl.CHANNEL_UP else SiteControl.CHANNEL_DOWN)
            return
        }
        val list = _channels.value
        if (list.isEmpty()) return
        val index = list.indexOfFirst { it.id == _current.value?.id }
        val next = if (index < 0) 0 else ((index + direction) % list.size + list.size) % list.size
        tune(list[next].id)
    }

    fun togglePlayPause() {
        if (siteActive) {
            site.click(SiteControl.PLAY_PAUSE)
            _ui.update { it.copy(sitePlaying = !it.sitePlaying) }
            return
        }
        if (!_ui.value.powerOn) {
            togglePower()
            return
        }
        engine.togglePlayPause()
    }

    fun pause() {
        if (siteActive) return
        engine.pause()
    }

    fun resume() {
        if (siteActive) return
        if (!_ui.value.powerOn) togglePower() else engine.player.play()
    }

    fun toggleMute() {
        if (siteActive) {
            showMessage("Original site mode: use VOL + / − on the site's own remote.")
            return
        }
        val muted = !_ui.value.muted
        _ui.update { it.copy(muted = muted) }
        engine.setVolume(_ui.value.volume, muted)
        viewModelScope.launch { prefs.setMuted(muted) }
    }

    fun adjustVolume(delta: Float) {
        if (siteActive) {
            site.click(if (delta >= 0f) SiteControl.VOLUME_UP else SiteControl.VOLUME_DOWN)
            _ui.update { it.copy(volume = (it.volume + delta).coerceIn(0f, 1f)) }
            return
        }
        val volume = (_ui.value.volume + delta).coerceIn(0f, 1f)
        _ui.update { it.copy(volume = volume, muted = false) }
        engine.setVolume(volume, false)
        viewModelScope.launch {
            prefs.setVolume(volume)
            prefs.setMuted(false)
        }
    }

    fun toggleFullscreen() {
        if (siteActive) {
            _ui.update { it.copy(fullscreen = !it.fullscreen) }
            return
        }
        _ui.update { it.copy(fullscreen = !it.fullscreen) }
    }

    fun togglePower() {
        if (siteActive) {
            site.click(SiteControl.POWER)
            _ui.update { it.copy(powerOn = !it.powerOn) }
            return
        }
        val powerOn = !_ui.value.powerOn
        _ui.update { it.copy(powerOn = powerOn) }
        if (!powerOn) {
            engine.pause()
        } else {
            val channel = _current.value ?: _channels.value.firstOrNull { it.isAvailable }
            channel?.let { engine.play(it, _ui.value.volume, _ui.value.muted) }
        }
    }

    fun openScreen(screen: TvScreen) = _ui.update { it.copy(screen = screen) }

    fun back(): Boolean {
        if (siteActive) {
            when {
                _ui.value.showPairing -> _ui.update { it.copy(showPairing = false) }
                _ui.value.showSiteDiagnostics -> _ui.update { it.copy(showSiteDiagnostics = false) }
                _ui.value.showSiteMenu -> _ui.update { it.copy(showSiteMenu = false) }
                _ui.value.screen != TvScreen.PLAYER -> _ui.update { it.copy(screen = TvScreen.PLAYER) }
                _ui.value.fullscreen -> _ui.update { it.copy(fullscreen = false) }
                site.canGoBack() -> return site.goBack()
                else -> _ui.update { it.copy(showSiteMenu = true) }
            }
            return true
        }
        var handled = true
        _ui.update {
            when {
                it.editingCatalog -> {
                    handled = true
                    it.copy(editingCatalog = false)
                }
                it.showPairing -> it.copy(showPairing = false)
                it.screen != TvScreen.PLAYER -> it.copy(screen = TvScreen.PLAYER)
                it.fullscreen -> it.copy(fullscreen = false)
                else -> {
                    handled = false
                    it
                }
            }
        }
        return handled
    }

    fun showPairing(show: Boolean = true) {
        if (show) hub.refreshAddress()
        _ui.update { it.copy(showPairing = show) }
    }

    fun rotatePin() {
        hub.rotatePin()
    }

    fun setViewMode(mode: TvMode) {
        val previous = _ui.value.viewMode
        if (previous == mode) {
            _ui.update { it.copy(screen = TvScreen.PLAYER) }
            return
        }
        _ui.update {
            it.copy(
                viewMode = mode,
                screen = TvScreen.PLAYER,
                fullscreen = false,
                showSiteMenu = false,
                showSiteDiagnostics = false
            )
        }
        viewModelScope.launch { prefs.setViewMode(mode.wire) }
        hub.setChannels(channelsForMode(_channels.value, mode).map(::toInfo))
        when (mode) {
            TvMode.ORIGINAL -> {
                _ui.update { it.copy(powerOn = true, sitePlaying = true) }
                engine.pause()
                showMessage("Original Zaman TV website mode")
            }
            TvMode.NATIVE -> {
                _current.value?.let { engine.play(it, _ui.value.volume, _ui.value.muted) }
                showMessage("Native player mode")
            }
        }
    }

    fun showSiteMenu(show: Boolean) = _ui.update { it.copy(showSiteMenu = show) }

    fun showSiteDiagnostics(show: Boolean) = _ui.update { it.copy(showSiteDiagnostics = show) }

    fun toggleFavorite(channelId: String) {
        viewModelScope.launch { prefs.toggleFavorite(channelId) }
    }

    fun setCrt(enabled: Boolean) {
        _ui.update { it.copy(crtEffects = enabled) }
        viewModelScope.launch { prefs.setCrtEffects(enabled) }
    }

    fun setBootAnimation(enabled: Boolean) {
        _ui.update { it.copy(bootAnimation = enabled) }
        viewModelScope.launch { prefs.setBootAnimation(enabled) }
    }

    fun markBooted() = _ui.update { it.copy(booted = true) }

    fun setSleep(minutes: Int) {
        _ui.update { it.copy(sleepMinutes = minutes, sleepRemainingSec = minutes * 60) }
        viewModelScope.launch { prefs.setSleepMinutes(minutes) }
        sleepJob?.cancel()
        if (minutes <= 0) {
            _ui.update { it.copy(sleepRemainingSec = 0) }
            return
        }
        sleepJob = viewModelScope.launch {
            var remaining = minutes * 60
            while (remaining > 0) {
                delay(1_000)
                remaining--
                _ui.update { it.copy(sleepRemainingSec = remaining) }
            }
            if (_ui.value.powerOn) togglePower()
            _ui.update { it.copy(sleepMinutes = 0) }
        }
    }

    fun editCatalog(editing: Boolean) = _ui.update { it.copy(editingCatalog = editing) }

    fun applyCatalogUrl(url: String) {
        viewModelScope.launch {
            _ui.update { it.copy(catalogUrl = url.trim(), editingCatalog = false) }
            prefs.setCatalogUrl(url)
            val result = repository.refreshCatalog(url.trim())
            val reloaded = repository.load()
            _channels.value = reloaded
            hub.setChannels(channelsForMode(reloaded, _ui.value.viewMode).map(::toInfo))
            result.fold(
                onSuccess = { count -> showMessage(if (count == 0) "Using bundled channels" else "Loaded $count channels from your catalogue") },
                onFailure = { error -> showMessage("Catalogue rejected: ${error.message ?: "unreadable"}") }
            )
            // Re-tune if the active channel gained or lost its source.
            _current.value?.let { active ->
                reloaded.firstOrNull { it.id == active.id }?.let { fresh ->
                    _current.value = fresh
                    if (!siteActive) engine.play(fresh, _ui.value.volume, _ui.value.muted)
                }
            }
        }
    }

    fun unpairAll() {
        hub.unpairAll()
        showMessage("All phones unpaired. A new PIN was issued.")
    }

    fun showMessage(text: String) {
        _ui.update { it.copy(message = text) }
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(4_000)
            _ui.update { it.copy(message = null) }
        }
    }

    fun retry() {
        if (siteActive) {
            site.reload()
            return
        }
        engine.retry()
    }

    private fun handleCommand(command: RemoteCommand) {
        when (command.action) {
            RemoteAction.UP, RemoteAction.CHANNEL_PREV -> previousChannel()
            RemoteAction.DOWN, RemoteAction.CHANNEL_NEXT -> nextChannel()
            RemoteAction.LEFT, RemoteAction.VOLUME_DOWN -> adjustVolume(-0.05f)
            RemoteAction.RIGHT, RemoteAction.VOLUME_UP -> adjustVolume(0.05f)
            RemoteAction.SELECT, RemoteAction.PLAY_PAUSE -> togglePlayPause()
            RemoteAction.BACK -> if (!back()) showMessage("Already on the TV home screen")
            RemoteAction.HOME -> _ui.update { it.copy(screen = TvScreen.PLAYER, fullscreen = false) }
            RemoteAction.MUTE -> toggleMute()
            RemoteAction.FULLSCREEN -> toggleFullscreen()
            RemoteAction.POWER -> togglePower()
            RemoteAction.OPEN_GUIDE -> _ui.update { it.copy(screen = TvScreen.GUIDE) }
            RemoteAction.OPEN_PAIRING -> _ui.update { it.copy(showPairing = true) }
            RemoteAction.SET_CHANNEL -> command.channelId?.let { tune(it) }
        }
    }

    private fun hasWebView(context: Application): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.webkit.WebView.getCurrentWebViewPackage() != null
        } else {
            true
        }
    }.getOrDefault(true)

    private fun toInfo(channel: Channel) = ChannelInfo(
        id = channel.id,
        name = channel.name,
        logoText = channel.logoText,
        category = channel.category,
        accent = channel.accent,
        available = channel.isAvailable
    )

    private fun channelsForMode(channels: List<Channel>, mode: TvMode): List<Channel> =
        if (mode == TvMode.ORIGINAL) {
            channels.filter { it.id in WEBSITE_STATION_IDS }
                .map { it.copy(siteOwnedPlayback = true) }
        } else {
            channels
        }

    private companion object {
        val WEBSITE_STATION_IDS = setOf("spacetoon", "spacepower", "arteenz", "mbc3")
    }

    override fun onCleared() {
        engine.release()
        super.onCleared()
    }
}
