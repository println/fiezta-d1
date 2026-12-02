package proto.media.fiezta.features.domain.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechSegmentsTest {

    @Test
    fun theFirstSegmentWithSpeechIsDeliveredOnce() {
        val segments = SpeechSegments()
        assertEquals(listOf("tela cheia"), segments.onSegment(listOf("tela cheia")))
        assertNull(segments.onSegment(listOf("recarregar")))
        assertFalse(segments.endedWithoutSpeech())
    }

    @Test
    fun silentSegmentsAreSkipped() {
        val segments = SpeechSegments()
        assertNull(segments.onSegment(emptyList()))
        assertNull(segments.onSegment(listOf(" ")))
        assertEquals(listOf("início"), segments.onSegment(listOf("", "início")))
    }

    @Test
    fun aSessionWithNoSpeechEndsWithoutResult() {
        val segments = SpeechSegments()
        segments.onSegment(emptyList())
        assertTrue(segments.endedWithoutSpeech())
    }
}
