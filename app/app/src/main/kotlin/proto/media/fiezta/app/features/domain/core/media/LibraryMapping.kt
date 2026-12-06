package proto.media.fiezta.app.features.domain.core.media

import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.QueueEntryDto
import proto.media.daybreak.dto.QueueShape
import proto.media.fiezta.player.LibraryItem
import proto.media.fiezta.player.PlayerLibrary

object LibraryMapping {

    const val RECENT_ITEMS = 20
    private const val NOW_PLAYING_ID = "now"
    private const val QUEUE_PREFIX = "queue:"
    private const val HISTORY_PREFIX = "history:"

    sealed class Pick {
        object NowPlaying : Pick()
        data class QueueItem(val id: Long) : Pick()
        data class HistoryItem(val uri: String) : Pick()
    }

    fun toLibrary(state: MediaStateDto) = PlayerLibrary(
        home = listOfNotNull(nowPlayingItem(state)),
        playlist = if (state.queue.shape == QueueShape.LIST) state.queue.entries.map(::queueItem) else emptyList(),
        history = recent(state.history)
    )

    fun pickOf(id: String): Pick? = when {
        id == NOW_PLAYING_ID -> Pick.NowPlaying
        id.startsWith(QUEUE_PREFIX) -> id.removePrefix(QUEUE_PREFIX).toLongOrNull()?.let { Pick.QueueItem(it) }
        id.startsWith(HISTORY_PREFIX) -> Pick.HistoryItem(id.removePrefix(HISTORY_PREFIX))
        else -> null
    }

    private fun nowPlayingItem(state: MediaStateDto): LibraryItem? {
        val track = state.track
        if (!track.hasMetadata) return null
        return LibraryItem(NOW_PLAYING_ID, track.title, track.artist, track.artworkUrl)
    }

    private fun queueItem(entry: QueueEntryDto) =
        LibraryItem(QUEUE_PREFIX + entry.id, entry.title, entry.subtitle, entry.iconUrl)

    private fun recent(history: List<HistoryEntryDto>) =
        history.distinctBy { it.uri }.take(RECENT_ITEMS).map {
            LibraryItem(HISTORY_PREFIX + it.uri, it.track.title, it.track.artist, it.track.artworkUrl)
        }
}
