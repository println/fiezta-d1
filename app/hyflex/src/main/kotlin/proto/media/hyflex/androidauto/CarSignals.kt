package proto.media.hyflex.androidauto

internal interface CarConnectionSignal {
    fun observe(listener: (connected: Boolean) -> Unit): AutoCloseable
}

internal interface CarModeExitSignal {
    fun observe(listener: () -> Unit): AutoCloseable
}
