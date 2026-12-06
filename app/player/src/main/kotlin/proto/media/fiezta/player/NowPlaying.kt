package proto.media.fiezta.player

data class NowPlaying(
    val state: State,
    val title: String,
    val artist: String,
    val artworkUrl: String,
    val durationMillis: Long,
    val positionMillis: Long,
    val speed: Float,
    val updatedAtMillis: Long,
    val actions: Set<Action>,
    val errorMessage: String,
    val queue: Queue = Queue.EMPTY
) {
    enum class State { NONE, CONNECTING, BUFFERING, PLAYING, PAUSED, STOPPED, ERROR }

    enum class Action { PLAY, PAUSE, STOP, SEEK_TO, FAST_FORWARD, REWIND, SKIP_TO_NEXT, SKIP_TO_PREVIOUS, SKIP_TO_QUEUE_ITEM }

    data class Queue(val title: String, val entries: List<QueueEntry>, val currentIndex: Int) {
        companion object {
            val EMPTY = Queue("", emptyList(), -1)
        }
    }

    data class QueueEntry(val id: Long, val title: String, val subtitle: String, val artworkUrl: String)

    companion object {
        val NOTHING = NowPlaying(State.NONE, "", "", "", 0L, 0L, 0f, 0L, emptySet(), "")
    }
}
