package proto.media.fiezta.app.features.domain.core.media

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.daybreak.dto.MediaQueueDto
import proto.media.daybreak.dto.QueueEntryDto
import proto.media.daybreak.dto.QueueShape
import proto.media.fiezta.browser.media.BrowserMediaQueue

class MediaQueueMappingTest {

    @Test
    fun `each entry is numbered by its position and keeps its url as uri`() {
        val queue = BrowserMediaQueue(
            title = "Mix",
            shape = BrowserMediaQueue.Shape.LIST,
            cursor = 1,
            entries = listOf(
                BrowserMediaQueue.Entry("a", "x", "art-a", "url-a"),
                BrowserMediaQueue.Entry("b", "y", "art-b", "url-b")
            )
        )

        assertEquals(
            MediaQueueDto(
                title = "Mix",
                entries = listOf(
                    QueueEntryDto(id = 0, title = "a", subtitle = "x", iconUrl = "art-a", uri = "url-a"),
                    QueueEntryDto(id = 1, title = "b", subtitle = "y", iconUrl = "art-b", uri = "url-b")
                ),
                cursor = 1,
                shape = QueueShape.LIST
            ),
            MediaQueueMapping.toQueue(queue)
        )
    }

    @Test
    fun `the empty browser queue is the empty daybreak queue`() {
        assertEquals(MediaQueueDto.EMPTY, MediaQueueMapping.toQueue(BrowserMediaQueue.EMPTY))
    }
}
