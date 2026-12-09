package proto.media.hyflex

import android.webkit.WebView
import org.json.JSONObject

internal fun WebView.callPage(function: String, vararg arguments: String?) {
    val quoted = arguments.joinToString(",") { it?.let(JSONObject::quote) ?: "null" }
    evaluateJavascript("window.__hyflexPage && window.__hyflexPage.$function($quoted)", null)
}

internal fun WebView.enterKeyboardText(text: String) = callPage("enterText", text)

internal fun WebView.sendKeyboardEnter() = callPage("sendEnter")

internal fun WebView.scrollActiveElementIntoView() = callPage("scrollActiveElementIntoView")

internal fun WebView.setMediaAspectRatio(mode: String) = callPage("setAspectRatio", mode)

internal fun WebView.setMediaPosition(position: Int) = callPage("setObjectPosition", MediaPosition.toObjectPosition(position))

internal fun WebView.setMediaColorMatrix(values: FloatArray?) =
    callPage("setColorMatrix", values?.joinToString(" "))

internal fun WebView.setMediaAudioChain(json: String?) = callPage("setAudioChain", json)
