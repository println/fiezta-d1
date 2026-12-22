package proto.media.hyflex.api

import android.content.Context
import android.view.ViewGroup
import android.webkit.WebSettings
import android.webkit.WebView
import proto.media.hyflex.errorpage.ErrorPageStyle
import proto.media.hyflex.media.playback.MediaElementEvent
import proto.media.hyflex.rendering.RenderMode

internal interface HyflexGearhead {
    val allowsExternalApps: Boolean
        get() = true

    val errorPageStyle: ErrorPageStyle?
        get() = null

    fun creationContext(): Context? = null

    fun configure(settings: WebSettings) = Unit

    fun onRenderModeChanged(view: WebView, mode: RenderMode) = Unit

    fun hostWithoutScreen(view: WebView): Context? = null

    fun onScreenHidden() = Unit

    fun beforeAttachToScreen(view: WebView, container: ViewGroup, attach: () -> Unit) = attach()

    fun onAttachedToScreen(view: WebView, container: ViewGroup, playback: PlaybackSnapshot) = Unit

    fun onViewDestroyed(view: WebView) = Unit

    fun admits(command: ObservedCommand): Boolean = true

    fun onMediaElementEvent(event: MediaElementEvent, positionSeconds: Double, playback: PlaybackSnapshot): ScreenTransitionAction =
        ScreenTransitionAction.None

    fun onDpadCenterOrTap(view: WebView) = Unit
}
