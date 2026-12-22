package proto.media.fiezta.browser.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentUrlsTest {

    @Test
    fun aLateReadingOfTheOldDocumentKeepsItsOwnUrl() {
        val urls = DocumentUrls()
        urls.record("video", "https://m.youtube.com/watch?v=a")
        urls.record("home", "https://m.youtube.com/")

        assertEquals("https://m.youtube.com/watch?v=a", urls.of("video"))
    }

    @Test
    fun aRouteChangeUpdatesTheUrlOfTheSameDocument() {
        val urls = DocumentUrls()
        urls.record("page", "https://m.youtube.com/watch?v=a")
        urls.record("page", "https://m.youtube.com/watch?v=b")

        assertEquals("https://m.youtube.com/watch?v=b", urls.of("page"))
    }

    @Test
    fun onlyTheLatestDocumentsAreKept() {
        val urls = DocumentUrls(capacity = 2)
        urls.record("a", "1")
        urls.record("b", "2")
        urls.record("c", "3")

        assertNull(urls.of("a"))
        assertEquals("3", urls.of("c"))
    }
}
