package proto.media.fiezta.browser.car.events

fun interface CarEventHandler {
    fun handle(event: CarEvent, commandId: String)
}
