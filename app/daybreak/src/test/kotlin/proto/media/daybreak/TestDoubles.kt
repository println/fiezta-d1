package proto.media.daybreak

import proto.media.daybreak.contract.ClientHandle
import proto.media.daybreak.contract.MediaClient
import proto.media.daybreak.contract.MediaLog
import proto.media.daybreak.contract.MediaRenderer
import proto.media.daybreak.contract.HistoryStore
import proto.media.daybreak.contract.SlotStore
import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaEventDto
import proto.media.daybreak.dto.MediaReadingDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaStateDto

class FakeRenderer(override val id: String = "car") : MediaRenderer {

    val commands = mutableListOf<MediaCommandDto>()

    override fun execute(command: MediaCommandDto, commandId: String) {
        commands += command
    }
}

class RecordingClient : MediaClient {

    val states = mutableListOf<MediaStateDto>()

    lateinit var handle: ClientHandle
        private set

    val last: MediaStateDto
        get() = states.last()

    override fun onConnected(handle: ClientHandle) {
        this.handle = handle
    }

    override fun onEvent(event: MediaEventDto) {
        when (event) {
            is MediaEventDto.StateChanged -> states += event.state
        }
    }
}

class RecordingLog : MediaLog {

    val debugged = mutableListOf<String>()
    val errors = mutableListOf<Pair<String, Throwable?>>()

    override fun debug(message: String) {
        debugged += message
    }

    override fun error(message: String, cause: Throwable?) {
        errors += message to cause
    }
}

class InMemorySlotStore : SlotStore {

    var snapshot: MediaSnapshotDto? = null

    override fun load(): MediaSnapshotDto? = snapshot

    override fun save(snapshot: MediaSnapshotDto) {
        this.snapshot = snapshot
    }

    override fun clear() {
        snapshot = null
    }
}

class InMemoryHistoryStore : HistoryStore {

    val entries = mutableListOf<HistoryEntryDto>()

    override fun load(): List<HistoryEntryDto> = entries.toList()

    override fun append(entry: HistoryEntryDto) {
        entries += entry
    }

    override fun removeOlderThan(playedAtMillis: Long) {
        entries.removeAll { it.playedAtMillis < playedAtMillis }
    }
}

class TestClock {

    private val pending = mutableListOf<Pair<Long, () -> Unit>>()

    var now = 0L
        private set

    fun read(): Long = now

    fun scheduleAt(atMillis: Long, action: () -> Unit) {
        pending += atMillis to action
    }

    fun advanceTo(millis: Long) {
        now = millis
        val due = pending.filter { it.first <= millis }
        due.forEach { pending.remove(it) }
        due.forEach { it.second() }
    }
}

fun playingVideo(
    title: String = "Track",
    artist: String = "Artist",
    positionSeconds: Double = 0.0,
    durationSeconds: Double = 212.0,
    playing: Boolean = true,
    canSkipNext: Boolean = true,
    canSkipPrevious: Boolean = true,
    mediaUri: String = "https://www.youtube.com/watch?v=abc"
) = MediaReadingDto.EMPTY.copy(
    hasMedia = true,
    playing = playing,
    positionSeconds = positionSeconds,
    durationSeconds = durationSeconds,
    playbackRate = 1.0,
    title = title,
    artist = artist,
    artworkUrl = "https://example.invalid/art.jpg",
    canSkipNext = canSkipNext,
    canSkipPrevious = canSkipPrevious,
    mediaUri = mediaUri
)
