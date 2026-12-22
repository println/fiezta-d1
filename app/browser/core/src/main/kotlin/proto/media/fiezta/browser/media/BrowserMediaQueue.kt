package proto.media.fiezta.browser.media

data class BrowserMediaQueue(
    val title: String,
    val shape: Shape,
    val cursor: Int,
    val entries: List<Entry>
) {
    enum class Shape { LIST, STREAM, NONE }

    data class Entry(val title: String, val subtitle: String, val artworkUrl: String, val url: String)

    companion object {
        val EMPTY = BrowserMediaQueue(title = "", shape = Shape.NONE, cursor = -1, entries = emptyList())
    }
}

fun interface BrowserQueueListener {
    fun onQueueChanged(queue: BrowserMediaQueue)
}
