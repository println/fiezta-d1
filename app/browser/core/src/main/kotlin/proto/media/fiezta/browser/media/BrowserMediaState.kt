package proto.media.fiezta.browser.media

data class BrowserMediaState(
    val playing: Boolean,
    val positionSeconds: Double,
    val durationSeconds: Double,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val canSkipNext: Boolean,
    val canSkipPrevious: Boolean,
    val mediaUri: String,
    val commandId: String? = null,
    val nextSample: Double = 0.0,
    val buffering: Boolean = false
)

fun interface BrowserMediaListener {
    fun onMediaChanged(state: BrowserMediaState)
}
