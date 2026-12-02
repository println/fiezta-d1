package proto.media.fiezta.hyflex.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class PageSpeechScriptTest {

    @Test
    fun transcriptsAreDeliveredAsEscapedStrings() {
        assertEquals(
            "window.__hyflexSpeech && window.__hyflexSpeech([\"o rappa\",\"say \\\"hi\\\" \\\\\\u000a\"], null)",
            PageSpeechScript.heard(listOf("o rappa", "say \"hi\" \\\n"))
        )
    }

    @Test
    fun failureIsDeliveredAsTheErrorName() {
        assertEquals(
            "window.__hyflexSpeech && window.__hyflexSpeech(null, \"not-allowed\")",
            PageSpeechScript.failed(PageSpeechErrors.NOT_ALLOWED)
        )
    }
}
