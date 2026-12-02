package proto.media.fiezta.support.webviewex.permission

import org.junit.Assert.assertEquals
import org.junit.Test

class MicrophonePolicyTest {

    @Test
    fun httpsPageAllowedByHostGetsTheMicrophone() {
        assertEquals(MicrophoneDecision.Allow, MicrophonePolicy.decide("https://m.youtube.com/") { true })
    }

    @Test
    fun httpsPageNotAllowedYetIsAskedByItsHost() {
        assertEquals(MicrophoneDecision.Ask("www.google.com"), MicrophonePolicy.decide("https://www.google.com/search?q=x") { false })
    }

    @Test
    fun plainHttpPageIsDeniedWithoutAsking() {
        assertEquals(MicrophoneDecision.Deny, MicrophonePolicy.decide("http://example.com/") { true })
    }

    @Test
    fun missingOrMalformedPageIsDenied() {
        assertEquals(MicrophoneDecision.Deny, MicrophonePolicy.decide(null) { true })
        assertEquals(MicrophoneDecision.Deny, MicrophonePolicy.decide("https://bad host/") { true })
    }
}
