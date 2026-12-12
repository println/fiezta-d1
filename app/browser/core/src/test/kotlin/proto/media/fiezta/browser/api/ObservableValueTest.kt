package proto.media.fiezta.browser.api

import org.junit.Assert.assertEquals
import org.junit.Test

class ObservableValueTest {

    @Test
    fun aChangeIsSetBeforeTheListenerHearsIt() {
        val value = ObservableValue(0)
        val heard = mutableListOf<Pair<Int, Int>>()
        value.addListener { heard.add(it to value.value) }

        value.value = 3

        assertEquals(listOf(3 to 3), heard)
    }

    @Test
    fun theSameValueIsNotAnnouncedAgain() {
        val value = ObservableValue(VoiceState.IDLE)
        var heard = 0
        value.addListener { heard++ }

        value.value = VoiceState.IDLE
        value.value = VoiceState.LISTENING
        value.value = VoiceState.LISTENING

        assertEquals(1, heard)
    }
}
