package proto.media.hyflex.api

import android.graphics.Bitmap
import android.view.KeyEvent
import proto.media.hyflex.pagescripts.DocumentStage
import proto.media.hyflex.media.MediaElementEvent
import proto.media.hyflex.navigation.NavigationFailure
import proto.media.hyflex.navigation.NavigationTransaction
import proto.media.hyflex.navigation.UrlChangeKind
import proto.media.hyflex.rendering.RenderMode
import proto.media.hyflex.microphone.PageSpeechRecognizer

interface HyflexListener {
    fun onMainFrameRequested(url: String) = Unit
    fun onNavigationStarted(transaction: NavigationTransaction, url: String, favicon: Bitmap?, isErrorDocument: Boolean) = Unit
    fun onPageFinished(url: String?, isErrorDocument: Boolean) = Unit
    fun onUrlChanged(url: String, kind: UrlChangeKind) = Unit
    fun onNavigationFailed(transaction: NavigationTransaction, failure: NavigationFailure) = Unit
    fun onDocumentStage(stage: DocumentStage, documentId: String, url: String?) = Unit
    fun onMediaElementEvent(event: MediaElementEvent, positionSeconds: Double, documentId: String) = Unit
    fun onMediaStateChanged(media: MediaState) = Unit
    fun onPlaybackVerdict(playback: PlaybackSnapshot) = Unit
    fun onEnvironmentEnded() = Unit
    fun onLoadingChanged(state: LoadingState) = Unit
    fun onIconReceived(url: String?, icon: Bitmap) = Unit
    fun onRenderModeChanged(mode: RenderMode) = Unit
    fun onSchemeFallback(url: String, host: String?) = Unit
    fun onExternalLinkBlocked(url: String, failure: NavigationFailure) = Unit
    fun onUnhandledKeyEvent(event: KeyEvent) = Unit
    fun onViewCreated() = Unit
    fun onViewDestroying() = Unit
    fun onViewDestroyed() = Unit
    fun onViewRecreated() = Unit
}

enum class RenderGoneResponse { DESTROY, RECREATE }

interface HyflexDelegate {
    fun initialUrl(): String? = null
    fun fallbackUrl(): String? = null
    fun onRenderProcessGone(): RenderGoneResponse = RenderGoneResponse.RECREATE
    fun askMicrophone(host: String, answer: (Boolean) -> Unit): Boolean = false
    fun pageSpeechRecognizer(): PageSpeechRecognizer? = null
}
