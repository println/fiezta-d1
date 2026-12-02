package proto.media.fiezta.support.webviewex.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class PageSpeechScriptTest {

    @Test
    fun transcriptsAreDeliveredAsEscapedStrings() {
        assertEquals(
            "window.__webviewexSpeech && window.__webviewexSpeech([\"o rappa\",\"say \\\"hi\\\" \\\\\\u000a\"], null)",
            PageSpeechScript.heard(listOf("o rappa", "say \"hi\" \\\n"))
        )
    }

    @Test
    fun failureIsDeliveredAsTheErrorName() {
        assertEquals(
            "window.__webviewexSpeech && window.__webviewexSpeech(null, \"not-allowed\")",
            PageSpeechScript.failed(PageSpeechErrors.NOT_ALLOWED)
        )
    }
}
