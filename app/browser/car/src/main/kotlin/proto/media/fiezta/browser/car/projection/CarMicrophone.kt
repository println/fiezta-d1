package proto.media.fiezta.browser.car.projection

import android.content.Intent
import android.media.AudioFormat
import android.os.Build
import android.os.ParcelFileDescriptor
import android.speech.RecognizerIntent
import android.support.car.Car
import android.support.car.media.CarAudioManager
import android.support.car.media.CarAudioRecord
import kotlin.concurrent.thread
import timber.log.Timber

class CarMicrophone private constructor(private val audio: CarAudioManager) {

    @Volatile
    private var listening = false

    fun streamInto(request: Intent): Boolean {
        val format: AudioFormat
        val record: CarAudioRecord
        val source: ParcelFileDescriptor
        val sink: ParcelFileDescriptor
        try {
            format = audio.audioRecordAudioFormat
            record = audio.createCarAudioRecord(audio.audioRecordMinBufferSize)
            ParcelFileDescriptor.createPipe().let { source = it[0]; sink = it[1] }
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Car microphone could not open")
            return false
        }
        request.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, source)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
            .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, format.sampleRate)
            .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
        listening = true
        thread(name = "car-microphone") { pump(record, sink) }
        return true
    }

    fun stop() {
        listening = false
    }

    private fun pump(record: CarAudioRecord, sink: ParcelFileDescriptor) {
        val buffer = ByteArray(record.bufferSize)
        val deadline = System.currentTimeMillis() + MAX_LISTENING_MILLIS
        try {
            ParcelFileDescriptor.AutoCloseOutputStream(sink).use { out ->
                record.startRecording()
                while (listening && System.currentTimeMillis() < deadline) {
                    val read = record.read(buffer, 0, buffer.size)
                    if (read > 0) out.write(buffer, 0, read)
                }
            }
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Car microphone stream ended")
        } finally {
            listening = false
            record.stop()
            record.release()
        }
    }

    companion object {
        private const val TAG = "CarMicrophone"
        private const val MAX_LISTENING_MILLIS = 10_000L

        fun of(car: Car?): CarMicrophone? {
            if (car == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
            return try {
                val audio = car.getCarManager(Car.AUDIO_SERVICE) as CarAudioManager
                if (audio.isAudioRecordSupported) CarMicrophone(audio) else null
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Car microphone unavailable")
                null
            }
        }
    }
}
