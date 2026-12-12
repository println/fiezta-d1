package proto.media.fiezta.app.config.wiring

import proto.media.fiezta.browser.media.BrowserMedia
import proto.media.fiezta.browser.media.BrowserMediaListener
import proto.media.fiezta.browser.media.BrowserMediaQueue
import proto.media.fiezta.browser.media.BrowserQueueListener

interface MediaPlayback {
    fun play(commandId: String)
    fun pause(commandId: String)
    fun stop(commandId: String)
    fun next(commandId: String)
    fun previous(commandId: String)
    fun seekTo(positionMillis: Long, commandId: String)
    fun seekBy(seconds: Int, commandId: String)
    fun open(uri: String, positionMillis: Long, commandId: String)
    fun addListener(listener: BrowserMediaListener)
    fun removeListener(listener: BrowserMediaListener)
    val queue: BrowserMediaQueue
    fun addQueueListener(listener: BrowserQueueListener)
    fun removeQueueListener(listener: BrowserQueueListener)
}

class BrowserMediaPlayback(private val media: BrowserMedia) : MediaPlayback {
    override fun play(commandId: String) = media.play(commandId)
    override fun pause(commandId: String) = media.pause(commandId)
    override fun stop(commandId: String) = media.stop(commandId)
    override fun next(commandId: String) = media.next(commandId)
    override fun previous(commandId: String) = media.previous(commandId)
    override fun seekTo(positionMillis: Long, commandId: String) = media.seekTo(positionMillis, commandId)
    override fun seekBy(seconds: Int, commandId: String) = media.seekBy(seconds, commandId)
    override fun open(uri: String, positionMillis: Long, commandId: String) = media.reliable.open(uri, positionMillis, commandId)
    override fun addListener(listener: BrowserMediaListener) = media.addListener(listener)
    override fun removeListener(listener: BrowserMediaListener) = media.removeListener(listener)
    override val queue: BrowserMediaQueue get() = media.queue
    override fun addQueueListener(listener: BrowserQueueListener) = media.addQueueListener(listener)
    override fun removeQueueListener(listener: BrowserQueueListener) = media.removeQueueListener(listener)
}
