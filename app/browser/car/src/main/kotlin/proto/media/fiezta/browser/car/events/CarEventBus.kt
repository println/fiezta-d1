package proto.media.fiezta.browser.car.events

import proto.media.fiezta.browser.car.CommandIds
import timber.log.Timber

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

    fun publish(event: CarEvent, forward: Boolean? = null, commandId: String = CommandIds.next()) {
        val owner = focus.lastOrNull()
        if (owner != null) {
            Timber.tag(TAG).d("[$commandId] event sent: $event, forward=$forward, to=${owner.javaClass.simpleName}")
            owner.handle(event, commandId)
            return
        }
        val routed = if (isPlaying()) asMedia(event, forward) else event
        Timber.tag(TAG).d("[$commandId] event sent: $event, forward=$forward, to=browser as $routed")
        browser.handle(routed, commandId)
    }

    fun publishHeldSeek(forward: Boolean, commandId: String) {
        if (focus.isNotEmpty() || !isPlaying()) {
            Timber.tag(TAG).d("[$commandId] held seek dropped: owner=${focus.lastOrNull()?.javaClass?.simpleName}, playing=${isPlaying()}")
            return
        }
        publish(CarEvent.COMMIT, forward, commandId)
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
