package proto.media.hyflex.pagescripts

import android.os.Handler
import android.os.Looper
import android.webkit.WebView
import java.lang.reflect.InvocationHandler
import java.util.concurrent.Executor

internal object NativePageEvents {

    fun install(webView: WebView, onDomContentLoaded: () -> Unit, onLoad: () -> Unit): Boolean {
        val boundary = WebViewProviderBoundary.of(webView, *FEATURES) ?: return false
        val listener = InvocationHandler { _, method, _ ->
            when (method.name.removeSuffix("Threadsafe")) {
                "getSupportedFeatures" -> FEATURES
                "onPageDOMContentLoadedEventFired" -> onDomContentLoaded().let { null }
                "onPageLoadEventFired" -> onLoad().let { null }
                else -> null
            }
        }
        val mainThread = Handler(Looper.getMainLooper())
        return runCatching { boundary.call("addWebViewNavigationListener", Executor { mainThread.post(it) }, listener) }.isSuccess
    }

    private val FEATURES = arrayOf("WEB_VIEW_NAVIGATION_LISTENER_V1", "WEB_VIEW_NAVIGATION_LISTENER_V2")
}
