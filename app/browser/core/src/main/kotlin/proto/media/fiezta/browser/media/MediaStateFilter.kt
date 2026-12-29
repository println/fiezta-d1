package proto.media.fiezta.browser.media

internal class MediaStateFilter {

    private enum class Phase { IDLE, BUFFERING, PLAYING, PAUSED }

    private var phase = Phase.IDLE
    private var page: BrowserMediaState? = null
    private var track: PluginTrack? = null
    private var previousTrackUri: String? = null
    private var pluginSeen = false

    var published: BrowserMediaState? = null
        private set

    fun onPage(state: BrowserMediaState?): BrowserMediaState? {
        page = state
        if (state == null) return if (phase == Phase.BUFFERING) null else leave()
        if (phase == Phase.BUFFERING) return playIfConfirmed()
        if (state.buffering) return startBuffering(state, previousUri = null)
        if (isTrackChange(state)) return startBuffering(state, previousUri = published?.mediaUri)
        phase = if (state.playing) Phase.PLAYING else Phase.PAUSED
        return publish(named(state))
    }

    fun onPluginTrack(track: PluginTrack?): BrowserMediaState? {
        if (track == this.track) return null
        this.track = track
        if (track != null) pluginSeen = true
        if (phase == Phase.BUFFERING) return playIfConfirmed() ?: nameBuffering()
        if (track?.ad == true) return page?.let { startBuffering(it, previousUri = null) }
        return page?.let { publish(named(it)) }
    }

    fun onTrackRequested(url: String? = null): BrowserMediaState? {
        val base = published ?: url?.let(::emptyStateAt) ?: return null
        val previousUri = if (url == null) published?.mediaUri else null
        page = null
        return startBuffering(if (url == null) base else base.copy(mediaUri = url), previousUri)
    }

    fun onPauseRequested() {
        if (phase == Phase.BUFFERING) phase = Phase.PAUSED
    }

    private fun isTrackChange(state: BrowserMediaState): Boolean {
        val publishedUri = published?.mediaUri ?: return false
        return state.mediaUri != publishedUri
    }

    private fun startBuffering(base: BrowserMediaState, previousUri: String?): BrowserMediaState? {
        phase = Phase.BUFFERING
        previousTrackUri = previousUri
        pluginSeen = track != null
        val before = published
        publish(base.copy(playing = true, buffering = true, positionSeconds = 0.0, durationSeconds = 0.0, title = "", artist = "", artworkUrl = ""))
        nameBuffering()
        return published.takeIf { it != before }
    }

    private fun emptyStateAt(url: String) = BrowserMediaState(
        playing = true,
        positionSeconds = 0.0,
        durationSeconds = 0.0,
        title = "",
        artist = "",
        artworkUrl = "",
        canSkipNext = false,
        canSkipPrevious = false,
        mediaUri = url
    )

    private fun playIfConfirmed(): BrowserMediaState? {
        val page = page ?: return null
        if (!page.playing || page.buffering || page.mediaUri == previousTrackUri) return null
        val track = track
        val isTheTrack = if (track == null) !pluginSeen else track.url == page.mediaUri && !track.ad
        if (!isTheTrack) return null
        phase = Phase.PLAYING
        return publish(named(page))
    }

    private fun nameBuffering(): BrowserMediaState? {
        val buffering = published ?: return null
        val track = track?.takeIf { it.url == buffering.mediaUri } ?: return null
        return publish(buffering.copy(title = track.title, artist = track.artist, artworkUrl = track.artworkUrl))
    }

    private fun leave(): BrowserMediaState? {
        phase = Phase.IDLE
        val left = published?.copy(playing = false, buffering = false)
        published = null
        return left
    }

    private fun publish(next: BrowserMediaState): BrowserMediaState? {
        if (next == published) return null
        published = next
        return next
    }

    private fun named(state: BrowserMediaState): BrowserMediaState {
        val track = track
        if (track == null || track.url != state.mediaUri) return state
        return state.copy(
            title = track.title,
            artist = track.artist.ifEmpty { state.artist },
            artworkUrl = track.artworkUrl.ifEmpty { state.artworkUrl }
        )
    }
}
