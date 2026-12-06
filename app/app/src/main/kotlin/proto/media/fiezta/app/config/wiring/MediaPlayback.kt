package proto.media.fiezta.app.config.wiring

import proto.media.fiezta.browser.media.BrowserMedia
import proto.media.fiezta.browser.media.BrowserMediaListener
import proto.media.fiezta.browser.media.BrowserMediaQueue
import proto.media.fiezta.browser.media.BrowserQueueListener

interface MediaPlayback {
    fun play()
    fun pause()
    fun stop()
    fun next()
    fun previous()
    fun seekTo(positionMillis: Long)
    fun seekBy(seconds: Int)
    fun open(uri: String, positionMillis: Long)
    fun addListener(listener: BrowserMediaListener)
    fun removeListener(listener: BrowserMediaListener)
    val queue: BrowserMediaQueue
    fun addQueueListener(listener: BrowserQueueListener)
    fun removeQueueListener(listener: BrowserQueueListener)
}

class BrowserMediaPlayback(private val media: BrowserMedia) : MediaPlayback {
    override fun play() = media.play()
    override fun pause() = media.pause()
    override fun stop() = media.stop()
    override fun next() = media.next()
    override fun previous() = media.previous()
    override fun seekTo(positionMillis: Long) = media.seekTo(positionMillis)
    override fun seekBy(seconds: Int) = media.seekBy(seconds)
    override fun open(uri: String, positionMillis: Long) = media.open(uri, positionMillis)
    override fun addListener(listener: BrowserMediaListener) = media.addListener(listener)
    override fun removeListener(listener: BrowserMediaListener) = media.removeListener(listener)
    override val queue: BrowserMediaQueue get() = media.queue
    override fun addQueueListener(listener: BrowserQueueListener) = media.addQueueListener(listener)
    override fun removeQueueListener(listener: BrowserQueueListener) = media.removeQueueListener(listener)
}
