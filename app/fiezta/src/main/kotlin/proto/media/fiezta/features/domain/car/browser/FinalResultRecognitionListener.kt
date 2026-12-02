package proto.media.fiezta.features.domain.car.browser

import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.SpeechRecognizer
import proto.media.fiezta.features.domain.core.voice.SpeechSegments

class FinalResultRecognitionListener(
    private val callbacks: Callbacks,
    private val visuals: RecognitionListener
) : RecognitionListener {

    private val segments = SpeechSegments()

    override fun onReadyForSpeech(params: Bundle?) = visuals.onReadyForSpeech(params)

    override fun onBeginningOfSpeech() {
        callbacks.onSpeechHeard()
        visuals.onBeginningOfSpeech()
    }

    override fun onRmsChanged(rmsdB: Float) = visuals.onRmsChanged(rmsdB)

    override fun onBufferReceived(buffer: ByteArray?) {}

    override fun onEndOfSpeech() = visuals.onEndOfSpeech()

    override fun onError(error: Int) {
        callbacks.onError(error)
    }

    override fun onResults(results: Bundle) {
        val candidates = candidatesIn(results)
        if (candidates.isNotEmpty()) {
            callbacks.onFinalResult(candidates)
        } else {
            callbacks.onError(NO_CANDIDATE)
        }
    }

    override fun onSegmentResults(segmentResults: Bundle) {
        segments.onSegment(candidatesIn(segmentResults))?.let(callbacks::onFinalResult)
    }

    override fun onEndOfSegmentedSession() {
        if (segments.endedWithoutSpeech()) callbacks.onError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
    }

    override fun onPartialResults(partialResults: Bundle?) = callbacks.onSpeechHeard()

    override fun onEvent(eventType: Int, params: Bundle?) {}

    private fun candidatesIn(results: Bundle): List<String> =
        results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()

    interface Callbacks {
        fun onFinalResult(candidates: List<String>)

        fun onError(error: Int)

        fun onSpeechHeard() {}
    }

    private companion object {
        const val NO_CANDIDATE = 0
    }
}
