package proto.media.hyflex.microphone

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import timber.log.Timber

class SystemPageSpeechRecognizer(private val context: Context) : PageSpeechRecognizer {

    private var recognizer: SpeechRecognizer? = null

    override fun listen(language: String, onResult: (List<String>) -> Unit, onFailure: (String) -> Unit) {
        stop()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) return onFailure(PageSpeechErrors.SERVICE_NOT_ALLOWED)
        val created = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = created
        created.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle) {
                stop()
                val transcripts = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                if (transcripts.isEmpty()) onFailure(PageSpeechErrors.NO_SPEECH) else onResult(transcripts)
            }

            override fun onError(error: Int) {
                Timber.tag(TAG).d("page speech error $error -> ${errorName(error)}")
                stop()
                onFailure(errorName(error))
            }

            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        created.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, MAX_TRANSCRIPTS)
        )
    }

    override fun stop() {
        recognizer?.destroy()
        recognizer = null
    }

    private companion object {
        const val MAX_TRANSCRIPTS = 5
        const val TAG = "HyflexSpeech"

        fun errorName(error: Int): String = when (error) {
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> PageSpeechErrors.NETWORK
            SpeechRecognizer.ERROR_AUDIO -> PageSpeechErrors.AUDIO_CAPTURE
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> PageSpeechErrors.NOT_ALLOWED
            SpeechRecognizer.ERROR_CLIENT -> PageSpeechErrors.ABORTED
            else -> PageSpeechErrors.NO_SPEECH
        }
    }
}
