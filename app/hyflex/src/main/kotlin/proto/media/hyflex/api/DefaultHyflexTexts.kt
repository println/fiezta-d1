package proto.media.hyflex.api

import android.graphics.Color
import proto.media.hyflex.navigation.NavigationFailure

object DefaultHyflexTexts : HyflexTexts {
    override fun title(failure: NavigationFailure) = "This page can't be opened"
    override fun message(failure: NavigationFailure) = "Check the address and the connection, then try again."
    override fun actionLabel(action: ErrorAction) = when (action) {
        ErrorAction.RETRY -> "Try again"
        ErrorAction.RETRY_HTTP -> "Open without HTTPS"
        ErrorAction.GO_BACK -> "Go back"
        ErrorAction.OPEN_EXTERNALLY -> "Open in another app"
        ErrorAction.CANCEL_RECOVERY -> "Stop"
    }
    override fun detailsLabel() = "Details"
    override fun recovering(attempt: Int, seconds: Int) = "Trying again in $seconds s (attempt $attempt)"
    override fun reconnecting() = "Reconnecting"
    override fun waitingForNetwork() = "Waiting for the network"
    override fun theme() = HyflexTheme(
        background = Color.rgb(17, 17, 17),
        surface = Color.rgb(34, 34, 34),
        text = Color.WHITE,
        mutedText = Color.LTGRAY,
        accent = Color.rgb(138, 180, 248),
        accentText = Color.BLACK,
        secondaryAccent = Color.rgb(68, 68, 68),
        statusText = Color.LTGRAY,
        iconTint = Color.WHITE
    )
    override fun microphoneQuestion(host: String) = "Allow $host to use the microphone?"
    override fun allowLabel() = "Allow"
    override fun cancelLabel() = "Cancel"
}
