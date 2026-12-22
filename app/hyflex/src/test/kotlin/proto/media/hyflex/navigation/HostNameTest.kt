package proto.media.hyflex.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HostNameTest {

    @Test
    fun wwwIsDropped() {
        assertEquals("youtube.com", HostName.of("https://www.youtube.com/watch?v=1"))
    }

    @Test
    fun nullMalformedOrHostlessGiveNull() {
        assertNull(HostName.of(null))
        assertNull(HostName.of("http://a b.com/"))
        assertNull(HostName.of("about:blank"))
    }
}
