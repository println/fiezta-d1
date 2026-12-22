package proto.media.hyflex.pagescripts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentLifecycleTest {

    private val lifecycle = DocumentLifecycle()

    @Test
    fun stageOfAnOldDocumentIsIgnored() {
        val old = lifecycle.begin()
        lifecycle.begin()
        assertEquals(emptyList<DocumentStage>(), lifecycle.enter(old, DocumentStage.DOM_READY))
    }

    @Test
    fun stickyStageIsReportedOnce() {
        val id = lifecycle.begin()
        lifecycle.enter(id, DocumentStage.DOM_READY)
        assertEquals(emptyList<DocumentStage>(), lifecycle.enter(id, DocumentStage.DOM_READY))
        assertTrue(lifecycle.hasReached(DocumentStage.DOM_READY))
    }

    @Test
    fun routeChangeCanRepeat() {
        val id = lifecycle.begin()
        assertEquals(listOf(DocumentStage.ROUTE_CHANGED), lifecycle.enter(id, DocumentStage.ROUTE_CHANGED))
        assertEquals(listOf(DocumentStage.ROUTE_CHANGED), lifecycle.enter(id, DocumentStage.ROUTE_CHANGED))
    }

    @Test
    fun loadedArrivingBeforeDomReadyEntersTheStagesInOrder() {
        val id = lifecycle.begin()
        lifecycle.enter(id, DocumentStage.COMMITTED)
        assertEquals(listOf(DocumentStage.DOM_READY, DocumentStage.LOADED), lifecycle.enter(id, DocumentStage.LOADED))
        assertEquals(emptyList<DocumentStage>(), lifecycle.enter(id, DocumentStage.DOM_READY))
    }
}
