package proto.media.fiezta.browser.api

interface BrowserStateListener {
    fun onPresenceChanged(presence: BrowserPresence) = Unit
    fun onEnvironmentEnded() = Unit
    fun onViewRecreated() = Unit
}
