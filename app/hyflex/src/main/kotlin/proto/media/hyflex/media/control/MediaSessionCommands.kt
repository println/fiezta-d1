package proto.media.hyflex.media.control

object MediaSessionCommands {

    fun play(): String = call("play")

    fun pause(): String = call("pause")

    fun seekTo(seconds: Int): String = call("seekTo", clampSeconds(seconds))

    fun seekTo(seconds: Double): String = call("seekTo", seconds.coerceAtLeast(0.0))

    fun seekBy(seconds: Int): String = call("seekBy", seconds)

    fun stop(): String = call("stop")

    fun nextTrack(): String = call("nextTrack")

    fun previousTrack(): String = call("previousTrack")

    fun markInterrupted(): String = call("markInterrupted")

    fun resumeIfInterrupted(): String = call("resumeIfInterrupted")

    fun observe(): String = call("observe")

    internal fun clampSeconds(seconds: Int): Int = seconds.coerceAtLeast(0)

    private fun call(method: String, argument: Number? = null): String =
        "window.__hyflexMedia && window.__hyflexMedia.$method(${argument ?: ""});"
}
