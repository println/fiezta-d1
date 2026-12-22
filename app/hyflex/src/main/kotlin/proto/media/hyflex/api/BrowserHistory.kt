package proto.media.hyflex.api

data class HistoryEntry(val rawIndex: Int, val url: String, val title: String?)

data class BrowserHistory(val entries: List<HistoryEntry>, val currentPosition: Int) {
    companion object {
        val EMPTY = BrowserHistory(emptyList(), -1)
    }
}
