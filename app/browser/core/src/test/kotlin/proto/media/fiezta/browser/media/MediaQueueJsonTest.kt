package proto.media.fiezta.browser.media

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaQueueJsonTest {

    @Test
    fun `a list keeps its title, cursor and entries with their urls`() {
        val queue = MediaQueueJson.parse(
            """{"shape":"list","title":"Mix","cursor":1,"entries":[
              {"title":"a","subtitle":"x","artwork":"art-a","url":"https://y/watch?v=a"},
              {"title":"b","subtitle":"y","artwork":"art-b","url":"https://y/watch?v=b"}]}"""
        )

        assertEquals(BrowserMediaQueue.Shape.LIST, queue.shape)
        assertEquals("Mix", queue.title)
        assertEquals(1, queue.cursor)
        assertEquals(
            BrowserMediaQueue.Entry(title = "b", subtitle = "y", artworkUrl = "art-b", url = "https://y/watch?v=b"),
            queue.entries[1]
        )
    }

    @Test
    fun `a stream with no title is read as a stream`() {
        val queue = MediaQueueJson.parse("""{"shape":"stream","cursor":0,"entries":[{"title":"a"}]}""")

        assertEquals(BrowserMediaQueue.Shape.STREAM, queue.shape)
        assertEquals("", queue.title)
        assertEquals(BrowserMediaQueue.Entry(title = "a", subtitle = "", artworkUrl = "", url = ""), queue.entries[0])
    }

    @Test
    fun `null is the empty queue`() {
        assertEquals(BrowserMediaQueue.EMPTY, MediaQueueJson.parse("null"))
    }

    @Test
    fun `invalid json is the empty queue`() {
        assertEquals(BrowserMediaQueue.EMPTY, MediaQueueJson.parse("{not json"))
    }
}
