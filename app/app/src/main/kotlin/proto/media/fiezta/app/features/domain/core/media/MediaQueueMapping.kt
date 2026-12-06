package proto.media.fiezta.app.features.domain.core.media

import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.QueueEntryDto
import proto.media.daybreak.dto.QueueShape
import proto.media.fiezta.browser.media.BrowserMediaQueue

object MediaQueueMapping {

    fun toQueue(queue: BrowserMediaQueue) = MediaQueueDto(
        title = queue.title,
        entries = queue.entries.mapIndexed { index, entry ->
            QueueEntryDto(
                id = index.toLong(),
                title = entry.title,
                subtitle = entry.subtitle,
                iconUrl = entry.artworkUrl,
                uri = entry.url
            )
        },
        cursor = queue.cursor,
        shape = when (queue.shape) {
            BrowserMediaQueue.Shape.LIST -> QueueShape.LIST
            BrowserMediaQueue.Shape.STREAM -> QueueShape.STREAM
            BrowserMediaQueue.Shape.NONE -> QueueShape.NONE
        }
    )
}
