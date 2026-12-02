package proto.media.fiezta.features.domain.core.media

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoFullscreenFailuresTest {

    @Test
    fun `one failure while a track is changing does not give up on the page`() {
        assertFalse(AutoFullscreenFailures().failedAt("page").gaveUpOn("page"))
    }

    @Test
    fun `ten failures in a row on the same page give up on it`() {
        val nine = (1..9).fold(AutoFullscreenFailures()) { failures, _ -> failures.failedAt("page") }
        assertFalse(nine.gaveUpOn("page"))

        val failures = nine.failedAt("page")

        assertTrue(failures.gaveUpOn("page"))
        assertFalse(failures.gaveUpOn("other"))
    }

    @Test
    fun `a failure on another page starts counting again`() {
        val failures = AutoFullscreenFailures().failedAt("a").failedAt("a").failedAt("b")

        assertFalse(failures.gaveUpOn("b"))
        assertFalse(failures.gaveUpOn("a"))
    }
}
