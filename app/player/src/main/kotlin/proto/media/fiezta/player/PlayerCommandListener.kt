package proto.media.fiezta.player

interface PlayerCommandListener {
    fun onPlay()
    fun onPause()
    fun onStop()
    fun onSkipToNext()
    fun onSkipToPrevious()
    fun onSeekTo(positionMillis: Long)
    fun onFastForward()
    fun onRewind()
    fun onSkipToQueueItem(id: Long)
    fun onPlayFromSearch(query: String)
    fun onPlayFromLibrary(id: String)
    fun onOpenApp()
}
