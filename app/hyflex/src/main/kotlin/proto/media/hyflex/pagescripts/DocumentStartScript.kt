package proto.media.hyflex.pagescripts

import android.os.Build
import android.webkit.WebView
import java.lang.reflect.InvocationHandler

// Same WebView provider entry points androidx.webkit uses for addDocumentStartJavaScript, reached by reflection
// because :hyflex takes no androidx dependency.
internal object DocumentStartScript {

    fun install(webView: WebView, script: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            val loader = WebView.getWebViewClassLoader()
            val factory = Class.forName(GLUE_FACTORY, false, loader)
                .getDeclaredMethod("createWebViewProviderFactory").invoke(null) as InvocationHandler
            val factoryInterface = Class.forName(FACTORY_INTERFACE, false, loader)
            val features = factory.invoke(null, factoryInterface.getDeclaredMethod("getSupportedFeatures"), null)
            if ((features as Array<*>).none { it == FEATURE }) return false
            val createWebView = factoryInterface.getDeclaredMethod("createWebView", WebView::class.java)
            val provider = factory.invoke(null, createWebView, arrayOf(webView)) as InvocationHandler
            val addScript = Class.forName(PROVIDER_INTERFACE, false, loader)
                .getDeclaredMethod("addDocumentStartJavaScript", String::class.java, Array<String>::class.java)
            provider.invoke(null, addScript, arrayOf(script, arrayOf("*")))
            true
        }.getOrDefault(false)
    }

    private const val GLUE_FACTORY = "org.chromium.support_lib_glue.SupportLibReflectionUtil"
    private const val FACTORY_INTERFACE = "org.chromium.support_lib_boundary.WebViewProviderFactoryBoundaryInterface"
    private const val PROVIDER_INTERFACE = "org.chromium.support_lib_boundary.WebViewProviderBoundaryInterface"
    private const val FEATURE = "DOCUMENT_START_SCRIPT:1"
}
