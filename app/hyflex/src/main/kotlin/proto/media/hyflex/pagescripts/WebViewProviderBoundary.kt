package proto.media.hyflex.pagescripts

import android.os.Build
import android.webkit.WebView
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method

// The WebView provider entry points androidx.webkit uses, reached by reflection because :hyflex takes no
// androidx dependency.
internal class WebViewProviderBoundary private constructor(
    private val loader: ClassLoader,
    private val provider: InvocationHandler
) {

    fun call(name: String, vararg arguments: Any?): Any? =
        provider.invoke(null, method(PROVIDER_INTERFACE, name), arguments)

    fun method(boundaryInterface: String, name: String): Method =
        Class.forName("$BOUNDARY_PACKAGE.$boundaryInterface", false, loader).declaredMethods.first { it.name == name }

    companion object {
        const val PROVIDER_INTERFACE = "WebViewProviderBoundaryInterface"
        private const val BOUNDARY_PACKAGE = "org.chromium.support_lib_boundary"
        private const val GLUE_FACTORY = "org.chromium.support_lib_glue.SupportLibReflectionUtil"

        fun of(webView: WebView, vararg anyOfFeatures: String): WebViewProviderBoundary? {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
            return runCatching {
                val loader = WebView.getWebViewClassLoader()
                val factory = Class.forName(GLUE_FACTORY, false, loader)
                    .getDeclaredMethod("createWebViewProviderFactory").invoke(null) as InvocationHandler
                val factoryInterface = Class.forName("$BOUNDARY_PACKAGE.WebViewProviderFactoryBoundaryInterface", false, loader)
                val features = factory.invoke(null, factoryInterface.getDeclaredMethod("getSupportedFeatures"), null) as Array<*>
                if (features.none { it in anyOfFeatures }) return null
                val createWebView = factoryInterface.getDeclaredMethod("createWebView", WebView::class.java)
                WebViewProviderBoundary(loader, factory.invoke(null, createWebView, arrayOf(webView)) as InvocationHandler)
            }.getOrNull()
        }
    }
}
