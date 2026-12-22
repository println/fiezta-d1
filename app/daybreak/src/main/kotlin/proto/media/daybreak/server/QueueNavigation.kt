package proto.media.daybreak.server

import proto.media.daybreak.config.MediaDefaults
import proto.media.daybreak.dto.MediaCommandDto
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.QueueEntryDto

internal object QueueNavigation {

    fun route(command: MediaCommandDto, queue: MediaQueueDto, positionMillis: Long): MediaCommandDto = when (command) {
        MediaCommandDto.SkipToNext -> openOr(command, queue.entries.getOrNull(queue.cursor + 1))
        MediaCommandDto.SkipToPrevious -> previous(queue, positionMillis)
        is MediaCommandDto.SkipToQueueItem -> openOr(command, queue.entries.firstOrNull { it.id == command.id })
        else -> command
    }

    private fun previous(queue: MediaQueueDto, positionMillis: Long): MediaCommandDto {
        if (queue.entries.isEmpty()) return MediaCommandDto.SkipToPrevious
        if (positionMillis > MediaDefaults.PREVIOUS_RESTARTS_AFTER_MILLIS) return MediaCommandDto.SeekTo(0L)
        val previous = queue.entries.getOrNull(queue.cursor - 1)?.takeIf { it.uri.isNotEmpty() }
        return previous?.let { MediaCommandDto.Open(it.uri, 0L) } ?: MediaCommandDto.SeekTo(0L)
    }

    private fun openOr(command: MediaCommandDto, entry: QueueEntryDto?): MediaCommandDto =
        entry?.uri?.takeIf { it.isNotEmpty() }?.let { MediaCommandDto.Open(it, 0L) } ?: command
}
