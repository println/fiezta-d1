package proto.media.fiezta.browser.car.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.support.v4.content.ContextCompat
import android.view.View
import com.github.zagum.speechrecognitionview.RecognitionProgressView
import proto.media.fiezta.browser.api.VoiceState
import proto.media.fiezta.browser.car.CAR_BROWSER_LOG_TAG
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.car.dialog.ui.CarDialog
import proto.media.fiezta.browser.car.events.CarEvent
import proto.media.fiezta.browser.car.events.CarEventBus
import proto.media.fiezta.browser.car.events.CarEventHandler
import proto.media.fiezta.browser.car.projection.CarMicrophone
import proto.media.fiezta.browser.car.prompts.ui.showCarToast
import proto.media.fiezta.browser.car.voice.ui.VoiceOverlay
import timber.log.Timber

class CarSpeechInput(
    private val context: Context,
    private val events: () -> CarEventBus,
    private val microphone: () -> CarMicrophone?,
    private val biasingPhrases: () -> List<String>,
    private val language: () -> String,
    private val reportState: (VoiceState) -> Unit,
    private val pauseMedia: () -> Unit,
    private val resumeMedia: () -> Unit,
    onWheelLeft: () -> Unit
) {

    private var recognizer: SpeechRecognizer? = null
    private var progressView: RecognitionProgressView? = null
    private var carMicrophone: CarMicrophone? = null
    private var overlay: View? = null

    private val wheelHandler = CarEventHandler { event, _ ->
        if (event == CarEvent.LEFT) onWheelLeft()
    }

    val isListening: Boolean
        get() = recognizer != null

    val isCommandPromptOpen: Boolean
        get() = overlay?.id == R.id.voice_command_prompt

    fun start(voiceOverlay: VoiceOverlay, onResult: (List<String>) -> Unit, onInterrupted: () -> Unit) {
        if (recognizer != null) stop(resumeVideo = false)
        pauseMedia()
        val container = voiceOverlay.container
        val visuals = voiceOverlay.progressView
        overlay = container
        events().take(wheelHandler)
        progressView = visuals
        val exitVoiceMode = View.OnClickListener {
            stop(resumeVideo = false)
            onInterrupted()
        }
        visuals.setOnClickListener(exitVoiceMode)
        voiceOverlay.closeButton.setOnClickListener(exitVoiceMode)

        val newRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        val listener = FinalResultRecognitionListener(object : FinalResultRecognitionListener.Callbacks {
            override fun onFinalResult(candidates: List<String>) {
                if (recognizer !== newRecognizer) return
                stop(resumeVideo = false)
                onResult(candidates)
            }

            override fun onError(error: Int) {
                if (recognizer !== newRecognizer) return
                Timber.tag(CAR_BROWSER_LOG_TAG).d("voice recognition error $error")
                showCarToast(container, context.getString(errorMessage(error)))
                stop(resumeVideo = false)
                onInterrupted()
            }

            override fun onSpeechHeard() {
                if (recognizer === newRecognizer && isCommandPromptOpen) {
                    (container as? CarDialog)?.restartDeadline()
                }
            }
        }, visuals = visuals)
        visuals.setRecognitionListener(null)
        newRecognizer.setRecognitionListener(listener)
        visuals.setColors(RECOGNITION_COLORS.map { ContextCompat.getColor(context, it) }.toIntArray())

        recognizer = newRecognizer
        val request = recognizerIntent()
        carMicrophone = microphone()?.takeIf { it.streamInto(request) }
        Timber.tag(CAR_BROWSER_LOG_TAG).i("Voice input from the ${if (carMicrophone != null) "car" else "phone"} microphone")
        newRecognizer.startListening(request)
        reportState(VoiceState.LISTENING)

        container.visibility = View.VISIBLE
        visuals.play()
    }

    fun stop(resumeVideo: Boolean) {
        events().release(wheelHandler)
        carMicrophone?.stop()
        carMicrophone = null
        recognizer?.let {
            it.cancel()
            it.destroy()
            reportState(VoiceState.IDLE)
        }
        recognizer = null
        progressView?.let {
            it.stop()
            it.setOnClickListener(null)
        }
        progressView = null
        overlay?.visibility = View.GONE
        overlay = null
        if (resumeVideo) resumeMedia()
    }

    private fun recognizerIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, language())
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, CANDIDATES)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            putExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(biasingPhrases()))
        }
    }

    private fun errorMessage(error: Int): Int = when (error) {
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER -> R.string.car_voice_search_network
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.car_voice_search_no_permission
        else -> R.string.car_voice_search_error
    }

    private companion object {
        const val CANDIDATES = 5
        val RECOGNITION_COLORS = intArrayOf(R.color.color1, R.color.color2, R.color.color3, R.color.color4, R.color.color5)
    }
}
