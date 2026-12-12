package proto.media.fiezta.player

interface PlayerCommandListener {
    fun onPlay(commandId: String)
    fun onPause(commandId: String)
    fun onStop(commandId: String)
    fun onSkipToNext(commandId: String)
    fun onSkipToPrevious(commandId: String)
    fun onSeekTo(positionMillis: Long, commandId: String)
    fun onFastForward(commandId: String)
    fun onRewind(commandId: String)
    fun onSkipToQueueItem(id: Long, commandId: String)
    fun onPlayFromSearch(query: String, commandId: String)
    fun onPlayFromLibrary(id: String, commandId: String)
    fun onOpenApp(commandId: String)
}
