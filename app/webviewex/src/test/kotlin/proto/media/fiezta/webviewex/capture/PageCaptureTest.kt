package proto.media.fiezta.webviewex.capture

import org.junit.Assert.assertEquals
import org.junit.Test

class PageCaptureTest {

    @Test
    fun thumbnailKeepsThePageProportion() {
        assertEquals(300 to 150, PageCapture.thumbnailSize(1080, 540, 300f))
    }

    @Test
    fun tallPageGivesATallThumbnail() {
        assertEquals(300 to 650, PageCapture.thumbnailSize(1080, 2340, 300f))
    }
}
