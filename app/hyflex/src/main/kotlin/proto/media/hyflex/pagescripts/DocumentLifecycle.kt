package proto.media.hyflex.pagescripts

import java.util.UUID

enum class DocumentStage(val jsName: String) {
    COMMITTED("committed"),
    DOM_READY("domReady"),
    LOADED("loaded"),
    IDLE("idle"),
    ROUTE_CHANGED("route");

    val isSticky: Boolean
        get() = this != ROUTE_CHANGED

    companion object {
        fun fromJs(name: String): DocumentStage? = values().firstOrNull { it.jsName == name }
    }
}

class DocumentLifecycle {

    var documentId: String = ""
        private set

    private val reached = mutableSetOf<DocumentStage>()
    private val waiting = mutableListOf<Pair<DocumentStage, () -> Unit>>()

    fun begin(): String {
        reached.clear()
        waiting.clear()
        documentId = UUID.randomUUID().toString()
        return documentId
    }

    fun hasReached(stage: DocumentStage): Boolean = stage in reached

    fun enter(documentId: String, stage: DocumentStage): List<DocumentStage> {
        if (documentId != this.documentId) return emptyList()
        if (!stage.isSticky) return listOf(stage).onEach(::release)
        if (stage in reached) return emptyList()
        val missing = STICKY_ORDER.take(STICKY_ORDER.indexOf(stage) + 1).filterNot { it in reached }
        reached.addAll(missing)
        return missing.onEach(::release)
    }

    private fun release(stage: DocumentStage) {
        val ready = waiting.filter { it.first == stage }
        waiting.removeAll(ready)
        ready.forEach { it.second() }
    }

    fun whenReached(documentId: String, stage: DocumentStage, action: () -> Unit): Boolean {
        if (documentId != this.documentId) return false
        if (stage in reached) {
            action()
        } else {
            waiting.add(stage to action)
        }
        return true
    }

    private companion object {
        val STICKY_ORDER = listOf(DocumentStage.COMMITTED, DocumentStage.DOM_READY, DocumentStage.LOADED, DocumentStage.IDLE)
    }
}
