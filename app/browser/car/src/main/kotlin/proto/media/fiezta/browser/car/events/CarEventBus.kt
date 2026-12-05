package proto.media.fiezta.browser.car.events

import android.util.Log

class CarEventBus(
    private val browser: CarEventHandler,
    private val isPlaying: () -> Boolean
) {
    private val focus = ArrayDeque<CarEventHandler>()

    fun take(handler: CarEventHandler) {
        focus.remove(handler)
        focus.addLast(handler)
    }

    fun release(handler: CarEventHandler) {
        focus.remove(handler)
    }

    fun publish(event: CarEvent, forward: Boolean? = null) {
        val owner = focus.lastOrNull()
        if (owner != null) {
            Log.d(TAG, "$event forward=$forward -> focused ${owner.javaClass.simpleName}")
            owner.handle(event)
            return
        }
        val routed = if (isPlaying()) asMedia(event, forward) else event
        Log.d(TAG, "$event forward=$forward -> browser as $routed")
        browser.handle(routed)
    }

    private companion object {
        const val TAG = "CarEventBus"
    }

    private fun asMedia(event: CarEvent, forward: Boolean?): CarEvent = when (event) {
        CarEvent.LEFT -> CarEvent.MEDIA_PREVIOUS
        CarEvent.RIGHT -> CarEvent.MEDIA_NEXT
        CarEvent.COMMIT -> when (forward) {
            true -> CarEvent.MEDIA_SEEK_FORWARD
            false -> CarEvent.MEDIA_SEEK_BACKWARD
            null -> CarEvent.MEDIA_PLAY_PAUSE
        }
        else -> event
    }
}
