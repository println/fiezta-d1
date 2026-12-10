package proto.media.hyflex

object CommandIds {

    private var last = 0L

    @Synchronized
    fun next(): String {
        last = maxOf(System.currentTimeMillis(), last + 1)
        return "hyflex:$last"
    }
}
