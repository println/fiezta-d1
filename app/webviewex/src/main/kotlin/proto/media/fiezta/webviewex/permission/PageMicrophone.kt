package proto.media.fiezta.webviewex.permission

import android.app.AlertDialog
import android.content.Context
import proto.media.fiezta.webviewex.WebViewExDelegate
import proto.media.fiezta.webviewex.WebViewExHost
import proto.media.fiezta.webviewex.WebViewExTexts
import proto.media.fiezta.webviewex.document.ScriptHost
import proto.media.fiezta.webviewex.speech.PageSpeechErrors
import proto.media.fiezta.webviewex.speech.PageSpeechRecognizer
import proto.media.fiezta.webviewex.speech.PageSpeechScript
import proto.media.fiezta.webviewex.speech.SystemPageSpeechRecognizer

internal class PageMicrophone(
    appContext: Context,
    private val host: WebViewExHost,
    private val texts: WebViewExTexts,
    private val delegate: WebViewExDelegate,
    private val scripts: ScriptHost,
    private val pageUrl: () -> String?,
    private val currentDocumentId: () -> String
) {

    var screenContext: Context? = null

    private val systemSpeech by lazy { SystemPageSpeechRecognizer(appContext) }
    private var activeSpeech: PageSpeechRecognizer? = null

    fun request(answer: (Boolean) -> Unit) {
        when (val decision = MicrophonePolicy.decide(pageUrl(), host::microphoneAllowed)) {
            MicrophoneDecision.Deny -> answer(false)
            MicrophoneDecision.Allow -> answer(true)
            is MicrophoneDecision.Ask -> ask(decision.host) { allowed ->
                if (allowed) host.rememberMicrophoneAllowed(decision.host)
                answer(allowed)
            }
        }
    }

    fun startSpeech(language: String) {
        val documentId = currentDocumentId()
        val deliver = { script: String -> scripts.evaluate(script, documentId); Unit }
        request { allowed ->
            if (!allowed) return@request deliver(PageSpeechScript.failed(PageSpeechErrors.NOT_ALLOWED))
            val recognizer = delegate.pageSpeechRecognizer() ?: systemSpeech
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

    private fun ask(site: String, answer: (Boolean) -> Unit) {
        if (delegate.askMicrophone(site, answer)) return
        val context = screenContext ?: return answer(false)
        var allowed = false
        AlertDialog.Builder(context)
            .setMessage(texts.microphoneQuestion(site))
            .setNegativeButton(texts.cancelLabel(), null)
            .setPositiveButton(texts.allowLabel()) { _, _ -> allowed = true }
            .setOnDismissListener { answer(allowed) }
            .show()
    }
}
