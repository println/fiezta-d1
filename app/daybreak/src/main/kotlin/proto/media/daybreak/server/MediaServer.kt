package proto.media.daybreak.server

import proto.media.daybreak.config.MediaDefaults
import proto.media.daybreak.contract.ClientHandle
import proto.media.daybreak.contract.HistoryStore
import proto.media.daybreak.contract.MediaClient
import proto.media.daybreak.contract.MediaLog
import proto.media.daybreak.contract.MediaRenderer
import proto.media.daybreak.contract.SlotStore
import proto.media.daybreak.dto.HistoryEntryDto
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaEventDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.MediaTrackDto

class MediaServer(
    private val clock: () -> Long,
    private val scheduleAt: (Long, () -> Unit) -> Unit,
    private val policy: ServerPolicy = ServerPolicy.DEFAULT,
    private val slotStore: SlotStore? = null,
    private val historyStore: HistoryStore? = null,
    private val log: MediaLog = MediaLog.SILENT,
    private val wallClock: () -> Long = clock
) {
    private val lock = Any()
    private val clients = mutableListOf<MediaClient>()
    private var current: MediaSession? = null
    private val host = Host(loadSlot(), loadHistory())

    val state: MediaStateDto
        get() = synchronized(lock) { current?.state ?: MediaStateDto.EMPTY }

    val slot: MediaSnapshotDto?
        get() = synchronized(lock) { host.slot }

    val history: List<HistoryEntryDto>
        get() = synchronized(lock) { host.history }

    fun register(renderer: MediaRenderer): MediaSession = synchronized(lock) {
        current?.let {
            if (it.rendererId == renderer.id) return it
            log.debug("renderer ${it.rendererId} replaced by ${renderer.id}, session closed")
            it.close()
        }
        log.debug("renderer ${renderer.id} registered")
        MediaSession(lock, renderer, policy, host, clock, scheduleAt, log).also {
            current = it
            broadcast(it.state)
        }
    }

    fun connect(client: MediaClient): ClientHandle = synchronized(lock) {
        clients += client
        log.debug("client connected, ${clients.size} now listening")
        ConnectedClient(client).also {
            client.onConnected(it)
            deliver(client, MediaEventDto.StateChanged(it.state))
        }
    }

    private fun loadSlot(): MediaSnapshotDto? = try {
        slotStore?.load().also {
            log.debug("slot read: uri=${it?.uri}, position=${it?.positionMillis}ms, interrupted=${it?.interrupted}")
        }
    } catch (e: Exception) {
        log.error("could not restore the slot", e)
        null
    }

    private fun loadHistory(): List<HistoryEntryDto> {
        val store = historyStore ?: return emptyList()
        val oldestKept = wallClock() - MediaDefaults.HISTORY_RETENTION_MILLIS
        return try {
            store.removeOlderThan(oldestKept)
            store.load().filter { it.playedAtMillis >= oldestKept }.sortedByDescending { it.playedAtMillis }
        } catch (e: Exception) {
            log.error("could not restore the history", e)
            emptyList()
        }
    }

    private var lastBroadcast: String? = null

    private fun broadcast(state: MediaStateDto, commandId: String = CommandIds.next()) = synchronized(lock) {
        val event = MediaEventDto.StateChanged(state)
        val summary = "${state.playback} \"${state.track.title}\" queue=${state.queue.entries.size}"
        if (summary != lastBroadcast) log.debug("[$commandId] out: $summary")
        lastBroadcast = summary
        clients.toList().forEach { deliver(it, event) }
    }

    private fun deliver(client: MediaClient, event: MediaEventDto) {
        try {
            client.onEvent(event)
        } catch (e: Exception) {
            clients -= client
            log.error("client threw while receiving an event and was disconnected", e)
        }
    }

    private inner class Host(
        override var slot: MediaSnapshotDto?,
        override var history: List<HistoryEntryDto>
    ) : SessionHost {

        private var lastPlayed: String? = null
        private var lastLoggedSlot: MediaSnapshotDto? = null

        override fun remember(snapshot: MediaSnapshotDto, commandId: String) {
            if (SlotLogPolicy.isWorthLogging(lastLoggedSlot, snapshot)) {
                log.debug("[$commandId] slot saved: uri=${snapshot.uri}, position=${snapshot.positionMillis}ms, duration=${snapshot.durationMillis}ms")
                lastLoggedSlot = snapshot
            }
            slot = snapshot
            try {
                slotStore?.save(snapshot)
            } catch (e: Exception) {
                log.error("could not remember the slot", e)
            }
        }

        override fun played(uri: String, track: MediaTrackDto, durationMillis: Long) {
            if (uri == lastPlayed) return
            lastPlayed = uri
            val entry = HistoryEntryDto(uri, track, durationMillis, wallClock())
            history = listOf(entry) + history
            try {
                historyStore?.append(entry)
            } catch (e: Exception) {
                log.error("could not record ${track.title} in the history", e)
            }
        }

        override fun publish(state: MediaStateDto, commandId: String) = broadcast(state, commandId)
    }

    private inner class ConnectedClient(private val client: MediaClient) : ClientHandle {

        override val state: MediaStateDto
            get() = synchronized(lock) { current?.state ?: MediaStateDto.EMPTY }

        override fun play(commandId: String) = send(MediaCommandDto.Play, commandId)

        override fun pause(commandId: String) = send(MediaCommandDto.Pause, commandId)

        override fun stop(commandId: String) = send(MediaCommandDto.Stop, commandId)

        override fun skipToNext(commandId: String) = send(MediaCommandDto.SkipToNext, commandId)

        override fun skipToPrevious(commandId: String) = send(MediaCommandDto.SkipToPrevious, commandId)

        override fun fastForward(commandId: String) = send(MediaCommandDto.FastForward, commandId)

        override fun rewind(commandId: String) = send(MediaCommandDto.Rewind, commandId)

        override fun seekTo(positionMillis: Long, commandId: String) = send(MediaCommandDto.SeekTo(positionMillis), commandId)

        override fun skipToQueueItem(id: Long, commandId: String) = send(MediaCommandDto.SkipToQueueItem(id), commandId)

        override fun open(uri: String, commandId: String) = send(MediaCommandDto.Open(uri, 0L), commandId)

        private fun send(command: MediaCommandDto, commandId: String) = synchronized(lock) {
            current?.send(command, commandId)
            Unit
        }
    }
}
