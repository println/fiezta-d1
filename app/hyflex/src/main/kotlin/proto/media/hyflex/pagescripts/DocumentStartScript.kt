package proto.media.hyflex.pagescripts

import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature

internal object DocumentStartScript {

    fun install(webView: WebView, script: String): (() -> Unit)? {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) return null
        val handler = WebViewCompat.addDocumentStartJavaScript(webView, script, setOf("*"))
        return { handler.remove() }
    }
}
