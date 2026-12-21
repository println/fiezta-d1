package proto.media.hyflex.api

import android.graphics.Bitmap
import android.view.KeyEvent
import proto.media.hyflex.media.control.CommandOutcome
import proto.media.hyflex.media.playback.MediaElementEvent
import proto.media.hyflex.navigation.NavigationFailure
import proto.media.hyflex.navigation.NavigationTransaction
import proto.media.hyflex.navigation.UrlChangeKind
import proto.media.hyflex.pagescripts.DocumentStage

interface NavigationListener {
    fun onMainFrameRequested(url: String) = Unit
    fun onNavigationStarted(transaction: NavigationTransaction, url: String, favicon: Bitmap?, isErrorDocument: Boolean) = Unit
    fun onPageFinished(url: String?, isErrorDocument: Boolean) = Unit
    fun onUrlChanged(url: String, kind: UrlChangeKind) = Unit
    fun onNavigationFailed(transaction: NavigationTransaction, failure: NavigationFailure) = Unit
    fun onLoadingChanged(state: LoadingState) = Unit
    fun onSchemeFallback(url: String, host: String?) = Unit
    fun onExternalLinkBlocked(url: String, failure: NavigationFailure) = Unit
    fun onRequestBlocked(url: String) = Unit
}

interface PageListener {
    fun onDocumentStage(stage: DocumentStage, documentId: String, url: String?) = Unit
    fun onIconReceived(url: String?, icon: Bitmap) = Unit
    fun onTitleChanged(url: String?, title: String) = Unit
    fun onUnhandledKeyEvent(event: KeyEvent) = Unit
    fun onDisplayChanged(display: PageDisplay) = Unit
}

interface MediaListener {
    fun onMediaStateChanged(media: MediaState) = Unit
    fun onMediaElementEvent(event: MediaElementEvent, positionSeconds: Double, documentId: String) = Unit
    fun onPlaybackVerdict(playback: PlaybackSnapshot) = Unit
    fun onMediaCommandEnded(commandId: String, command: String, outcome: CommandOutcome) = Unit
}

interface BrowserListener {
    fun onViewCreated() = Unit
    fun onViewDestroying() = Unit
    fun onViewDestroyed() = Unit
    fun onViewRecreated() = Unit
    fun onPresenceChanged(presence: Presence) = Unit
    fun onEnvironmentEnded() = Unit
}
