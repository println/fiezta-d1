package proto.media.hyflex

import android.view.KeyEvent
import android.webkit.WebView
import org.json.JSONObject

private const val ACTIVATION_KEY_CODE = KeyEvent.KEYCODE_F10

internal fun WebView.callPage(function: String, vararg arguments: String) {
    val quoted = arguments.joinToString(",") { JSONObject.quote(it) }
    evaluateJavascript("window.__hyflexPage && window.__hyflexPage.$function($quoted)", null)
}

internal fun WebView.enterKeyboardText(text: String) = callPage("enterText", text)

internal fun WebView.sendKeyboardEnter() = callPage("sendEnter")

internal fun WebView.scrollActiveElementIntoView() = callPage("scrollActiveElementIntoView")

internal fun WebView.setMediaAspectRatio(mode: String) = callPage("setAspectRatio", mode)

// Chromium only honours requestFullscreen() inside a transient user activation, and a tap on a
// native View never reaches the page. A key event dispatched into the WebView is an activation
// triggering event, unlike a synthesized touch, and activates no link. Removing it makes the
// control fail silently with "Permissions check failed".
private fun WebView.grantUserActivation() {
    dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, ACTIVATION_KEY_CODE))
    dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP, ACTIVATION_KEY_CODE))
}

internal fun WebView.requestMediaFullScreen() {
    requestFocus()
    grantUserActivation()
    callPage("requestFullScreen")
}
