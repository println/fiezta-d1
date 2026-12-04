package proto.media.hyflex.microphone

import android.content.Context
import proto.media.hyflex.api.HyflexPolicy
import proto.media.hyflex.scripts.PageScripts

internal class PageMicrophone(
    appContext: Context,
    private val policy: () -> HyflexPolicy,
    private val scripts: PageScripts,
    private val pageUrl: () -> String?,
    private val currentDocumentId: () -> String
) {

    private val systemSpeech by lazy { SystemPageSpeechRecognizer(appContext) }
    private var activeSpeech: PageSpeechRecognizer? = null

    fun request(answer: (Boolean) -> Unit) {
        val host = MicrophonePolicy.requestingHost(pageUrl()) ?: return answer(false)
        policy().requestMicrophone(host, answer)
    }

    fun startSpeech(language: String) {
        val documentId = currentDocumentId()
        val deliver = { script: String -> scripts.evaluateFor(script, documentId); Unit }
        request { allowed ->
            if (!allowed) return@request deliver(PageSpeechScript.failed(PageSpeechErrors.NOT_ALLOWED))
            val recognizer = policy().pageSpeechRecognizer() ?: systemSpeech
            activeSpeech = recognizer
            recognizer.listen(
                language,
                { transcripts -> deliver(PageSpeechScript.heard(transcripts)) },
                { error -> deliver(PageSpeechScript.failed(error)) }
            )
        }
    }

    fun stopSpeech() {
        activeSpeech?.stop()
        activeSpeech = null
    }
}
