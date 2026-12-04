package proto.media.hyflex.microphone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MicrophonePolicyTest {

    @Test
    fun httpsPageAsksByItsHost() {
        assertEquals("www.google.com", MicrophonePolicy.requestingHost("https://www.google.com/search?q=x"))
    }

    @Test
    fun plainHttpPageIsDeniedWithoutAsking() {
        assertNull(MicrophonePolicy.requestingHost("http://example.com/"))
    }

    @Test
    fun missingOrMalformedPageIsDenied() {
        assertNull(MicrophonePolicy.requestingHost(null))
        assertNull(MicrophonePolicy.requestingHost("https://bad host/"))
    }
}
