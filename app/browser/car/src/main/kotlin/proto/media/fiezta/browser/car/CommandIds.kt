package proto.media.fiezta.browser.car

object CommandIds {

    private var last = 0L

    @Synchronized
    fun next(): String {
        last = maxOf(System.currentTimeMillis(), last + 1)
        return "browser-car:$last"
    }
}
