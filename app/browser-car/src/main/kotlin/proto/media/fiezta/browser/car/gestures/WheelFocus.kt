package proto.media.fiezta.browser.car.gestures

fun interface WheelCommandHandler {
    fun handle(command: WheelCommand)
}

class WheelFocus(private val base: WheelCommandHandler) {

    private val stack = ArrayDeque<WheelCommandHandler>()

    fun take(handler: WheelCommandHandler) {
        stack.remove(handler)
        stack.addLast(handler)
    }

    fun release(handler: WheelCommandHandler) {
        stack.remove(handler)
    }

    fun dispatch(command: WheelCommand) = (stack.lastOrNull() ?: base).handle(command)
}
