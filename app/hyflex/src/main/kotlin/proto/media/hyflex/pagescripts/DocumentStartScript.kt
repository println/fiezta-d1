package proto.media.hyflex.pagescripts

import android.webkit.WebView
import java.lang.reflect.InvocationHandler

internal object DocumentStartScript {

    fun install(webView: WebView, script: String): (() -> Unit)? {
        val boundary = WebViewProviderBoundary.of(webView, FEATURE) ?: return null
        return runCatching {
            val handle = boundary.call("addDocumentStartJavaScript", script, arrayOf("*")) as InvocationHandler
            val remove = boundary.method("ScriptHandlerBoundaryInterface", "remove")
            val removal: () -> Unit = { runCatching { handle.invoke(null, remove, null) } }
            removal
        }.getOrNull()
    }

    private const val FEATURE = "DOCUMENT_START_SCRIPT:1"
}
