package proto.media.hyflex.scripts

import android.webkit.ValueCallback
import android.webkit.WebView
import java.util.concurrent.CopyOnWriteArrayList
import proto.media.hyflex.pagescripts.DocumentLifecycle
import proto.media.hyflex.pagescripts.DocumentStage
import proto.media.hyflex.pagescripts.DocumentStartScript
import timber.log.Timber

class PageScripts internal constructor(
    private val lifecycle: DocumentLifecycle,
    private val view: () -> WebView?
) {

    private val registered = CopyOnWriteArrayList<PageScript>()
    private val bridges = LinkedHashMap<String, Any>()
    private var documentStartSupported = false

    fun add(source: String, runAt: RunAt = RunAt.DOCUMENT_IDLE): PageScript {
        val script = PageScript(source, runAt, this)
        registered.add(script)
        if (runAt == RunAt.DOCUMENT_START) view()?.let { installAtDocumentStart(it, script) }
        return script
    }

    fun evaluate(script: String): Boolean {
        val current = view() ?: return false.also { Timber.tag(TAG).d("script dropped: no page") }
        current.evaluateJavascript(script, null)
        return true
    }

    fun evaluate(script: String, callback: (String) -> Unit) {
        val current = view() ?: return Timber.tag(TAG).d("script dropped: no page")
        current.evaluateJavascript(script, ValueCallback { result -> callback(result) })
    }

    fun addBridge(name: String, bridge: Any) {
        bridges[name] = bridge
        view()?.addJavascriptInterface(bridge, name)
    }

    internal fun remove(script: PageScript) {
        registered.remove(script)
        script.removeFromDocumentStart?.invoke()
        script.removeFromDocumentStart = null
    }

    internal fun evaluateFor(script: String, documentId: String): Boolean {
        if (documentId != lifecycle.documentId) {
            Timber.tag(TAG).d("script dropped: document $documentId is gone")
            return false
        }
        return evaluate(script)
    }

    internal fun onViewCreated(created: WebView): Boolean {
        bridges.forEach { (name, bridge) -> created.addJavascriptInterface(bridge, name) }
        documentStartSupported = true
        registered.filter { it.runAt == RunAt.DOCUMENT_START }.forEach { installAtDocumentStart(created, it) }
        return documentStartSupported
    }

    internal fun onDocumentCommitted() {
        if (!documentStartSupported) run(RunAt.DOCUMENT_START)
    }

    internal fun onStage(stage: DocumentStage) {
        when (stage) {
            DocumentStage.DOM_READY -> run(RunAt.DOCUMENT_END)
            DocumentStage.IDLE -> run(RunAt.DOCUMENT_IDLE)
            else -> Unit
        }
    }

    private fun run(runAt: RunAt) {
        registered.filter { it.runAt == runAt }.forEach { evaluate(it.source) }
    }

    private fun installAtDocumentStart(target: WebView, script: PageScript) {
        script.removeFromDocumentStart?.invoke()
        script.removeFromDocumentStart = DocumentStartScript.install(target, script.source)
        if (script.removeFromDocumentStart == null) documentStartSupported = false
    }

    private companion object {
        const val TAG = "HyflexBrowser"
    }
}

class PageScript internal constructor(
    val source: String,
    val runAt: RunAt,
    private val owner: PageScripts
) {
    internal var removeFromDocumentStart: (() -> Unit)? = null

    fun remove() = owner.remove(this)
}
