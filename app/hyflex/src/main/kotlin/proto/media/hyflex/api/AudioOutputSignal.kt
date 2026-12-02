package proto.media.hyflex.api

internal interface AudioOutputSignal {
    fun observe(listener: (AudioOutputState) -> Unit): AutoCloseable
}
