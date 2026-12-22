package proto.media.daybreak.server

import proto.media.daybreak.config.MediaDefaults
import proto.media.daybreak.contract.MediaLog
import proto.media.daybreak.contract.MediaRenderer
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.MediaReadingDto
import proto.media.daybreak.dto.MediaSnapshotDto
import proto.media.daybreak.dto.MediaStateDto
import proto.media.daybreak.dto.MediaTrackDto
import proto.media.daybreak.dto.RendererAvailability
import proto.media.daybreak.dto.RendererEventDto

class MediaSession internal constructor(
    private val lock: Any,
    private val renderer: MediaRenderer,
    private val policy: ServerPolicy,
    private val host: SessionHost,
    private val clock: () -> Long,
    private val scheduleAt: (Long, () -> Unit) -> Unit,
    private val log: MediaLog
) {
    private var reading = MediaReadingDto.EMPTY
    private var readAtMillis = 0L
    private var queue = MediaQueueDto.EMPTY
    private var availability = RendererAvailability.ABSENT
    private var echo: CommandEcho? = null
    private var pendingSeekMillis: Long? = null
    private var stopped = false
    private var error: String? = null
    private var loadFailed = false
    private var playingUri: String? = null
    private var open = true

    val rendererId: String
        get() = renderer.id

    private var published = MediaStateDto.EMPTY
    private var currentCommandId = CommandIds.next()

    val state: MediaStateDto
        get() = synchronized(lock) { published }

    val slot: MediaSnapshotDto?
        get() = synchronized(lock) { host.slot }

    val pendingCommand: MediaCommandDto?
        get() = synchronized(lock) { echo?.command }

    init {
        synchronized(lock) {
            restore()
            republish()
        }
    }

    fun report(event: RendererEventDto) = synchronized(lock) {
        if (!open) return
        if (event is RendererEventDto.Read) currentCommandId = event.commandId ?: CommandIds.next()
        if (event !is RendererEventDto.Read || event.reading.playing != reading.playing || event.reading.trackIdentity != reading.trackIdentity) {
            log.debug("[$currentCommandId] in $event")
        }
        when (event) {
            is RendererEventDto.Read -> {
                if (event.reading.playing || event.reading.trackIdentity != reading.trackIdentity) {
                    stopped = false
                }
                if (event.reading.playing) clearFailure()
                reading = event.reading
                readAtMillis = clock()
                pendingSeekMillis = null
                if (echo?.survives(event.reading, clock()) == false) echo = null
            }
            is RendererEventDto.QueueRead -> queue = event.queue
            is RendererEventDto.AvailabilityChanged -> {
                if (availability != event.availability) {
                    log.debug("renderer ${renderer.id} is now ${event.availability}")
                }
                availability = event.availability
            }
            is RendererEventDto.Failed -> {
                error = event.message
                loadFailed = !reading.hasMedia || availability != RendererAvailability.READY
                log.debug("[$currentCommandId] renderer ${renderer.id} failed (loading=$loadFailed): ${event.message}")
            }
        }
        recordIfPlaying()
        republish()
        remember()
    }

    fun send(command: MediaCommandDto, commandId: String = CommandIds.next()) = synchronized(lock) {
        if (!open) return
        currentCommandId = commandId
        if (availability == RendererAvailability.ABSENT) {
            log.debug("[$commandId] $command discarded, renderer ${renderer.id} is absent")
            return
        }
        val routed = backwardOnLive(QueueNavigation.route(command, queue, positionMillis()))
        if (routed != command) log.debug("[$commandId] $command resolved as $routed")
        clearFailure()
        execute(routed, commandId)
    }

    private fun backwardOnLive(command: MediaCommandDto): MediaCommandDto {
        if (command !is MediaCommandDto.SeekTo || !reading.live) return command
        return MediaCommandDto.SeekTo(command.positionMillis.coerceAtMost(positionMillis()))
    }

    private fun clearFailure() {
        error = null
        loadFailed = false
    }

    private fun execute(command: MediaCommandDto, commandId: String) {
        log.debug("[$commandId] $command sent to renderer ${renderer.id}")
        val stopping = command == MediaCommandDto.Stop
        if (stopped != stopping) {
            stopped = stopping
            republish()
        }
        expect(command)
        if (command is MediaCommandDto.SeekTo) {
            pendingSeekMillis = command.positionMillis
            republish()
        }
        renderer.execute(command, commandId)
    }

    private fun expect(command: MediaCommandDto) = synchronized(lock) {
        if (!open) return
        val echoed = CommandEcho.of(command, clock() + policy.commandTimeoutMillis) ?: return
        echo = echoed
        republish()
        scheduleAt(echoed.expiresAtMillis) { expire(echoed) }
    }

    fun close() = synchronized(lock) {
        open = false
        log.debug("session of renderer ${renderer.id} closed")
    }

    private fun expire(echoed: CommandEcho) = synchronized(lock) {
        if (echo !== echoed) return
        if (!echoed.survives(reading, clock())) echo = null
        if (echoed.expectsPlaying && !reading.playing) openSlot()
        republish()
    }

    private fun openSlot() {
        val slot = host.slot?.takeIf { it.uri.isNotEmpty() } ?: return
        log.debug("[$currentCommandId] play did not start: opening the slot ${slot.uri} at ${slot.positionMillis}ms")
        execute(MediaCommandDto.Open(slot.uri, slot.positionMillis), currentCommandId)
    }

    private fun republish() {
        val previous = published
        published = project()
        if (worthEventing(previous, published)) host.publish(published, currentCommandId)
    }

    private fun worthEventing(previous: MediaStateDto, next: MediaStateDto): Boolean =
        previous.withoutPosition() != next.withoutPosition() || next.movedWhileStill(previous)

    private fun MediaStateDto.movedWhileStill(previous: MediaStateDto) =
        playback != MediaStateDto.Playback.PLAYING && progress.positionMillis != previous.progress.positionMillis

    private fun MediaStateDto.withoutPosition() =
        copy(progress = progress.copy(positionMillis = 0L, updatedAtMillis = 0L))

    private fun project(): MediaStateDto {
        val projected = StateProjection.project(
            reading = reading,
            queue = queue,
            history = host.history,
            echo = echo,
            rendererId = renderer.id,
            availability = availability,
            stopped = stopped,
            error = error,
            loadFailed = loadFailed,
            nowMillis = clock()
        )
        val seek = pendingSeekMillis ?: return projected
        return projected.copy(progress = projected.progress.copy(positionMillis = seek))
    }

    private fun positionMillis(): Long = reading.positionMillisAfter(clock() - readAtMillis)

    private fun restore() {
        val snapshot = host.slot ?: return
        log.debug("restored for renderer ${renderer.id}: uri=${snapshot.uri}, position=${snapshot.positionMillis}ms")
        reading = MediaReadingDto.EMPTY.copy(
            title = snapshot.track.title,
            artist = snapshot.track.artist,
            artworkUrl = snapshot.track.artworkUrl,
            trackId = snapshot.track.identity,
            mediaUri = snapshot.uri,
            positionSeconds = snapshot.positionMillis / MediaDefaults.MILLIS_PER_SECOND.toDouble(),
            durationSeconds = snapshot.durationMillis / MediaDefaults.MILLIS_PER_SECOND.toDouble()
        )
        queue = snapshot.queue
    }

    private fun recordIfPlaying() {
        if (!reading.playing) {
            playingUri = null
            return
        }
        val uri = reading.mediaUri
        if (uri == playingUri) return
        playingUri = uri
        scheduleAt(clock() + MediaDefaults.HISTORY_MIN_PLAY_MILLIS) { recordIfStillPlaying(uri) }
    }

    private fun recordIfStillPlaying(uri: String) = synchronized(lock) {
        if (!open || playingUri != uri) return@synchronized
        val track = MediaTrackDto(reading.trackIdentity, reading.title, reading.artist, reading.artworkUrl)
        val durationMillis = (reading.durationSeconds * MediaDefaults.MILLIS_PER_SECOND).toLong()
        host.played(uri, track, durationMillis)
        republish()
    }

    private fun remember() {
        if (!published.track.hasMetadata) return
        val snapshot = MediaSnapshotDto(
            uri = reading.mediaUri,
            track = published.track,
            positionMillis = published.progress.positionMillis,
            durationMillis = published.progress.durationMillis,
            queue = published.queue
        )
        host.remember(snapshot, currentCommandId)
    }
}
