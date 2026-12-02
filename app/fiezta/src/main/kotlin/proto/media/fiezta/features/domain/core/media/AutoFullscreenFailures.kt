package proto.media.fiezta.features.domain.core.media

data class AutoFullscreenFailures(private val url: String? = null, private val inARow: Int = 0) {

    fun failedAt(url: String?): AutoFullscreenFailures =
        AutoFullscreenFailures(url, if (url == this.url) inARow + 1 else 1)

    fun gaveUpOn(url: String?): Boolean = url == this.url && inARow >= GIVE_UP_AFTER

    private companion object {
        const val GIVE_UP_AFTER = 10
    }
}
