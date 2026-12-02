package proto.media.hyflex.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceCallbackOrderTest {

    private val tracker = NavigationTracker()

    @Test
    fun loadedPageReportsItsUrlBeforeFinishing() {
        tracker.begin(NavigationOrigin.APP, "lab", "http://127.0.0.1/lab")
        tracker.onPageStarted("http://127.0.0.1/lab")
        assertEquals(UrlChangeKind.NEW_DOCUMENT, tracker.onUrlCommitted("http://127.0.0.1/lab", isReload = false))
        assertEquals(NavigationState.SUCCEEDED, tracker.onPageFinished("http://127.0.0.1/lab")?.state)
    }

    @Test
    fun failedPageReportsItsUrlAfterFailingAndFinishing() {
        tracker.begin(NavigationOrigin.APP, "x.invalid", "http://x.invalid/")
        tracker.onPageStarted("http://x.invalid/")
        tracker.mainFrameFailure("http://x.invalid/")
        tracker.onPageFinished("http://x.invalid/")
        assertEquals(UrlChangeKind.NEW_DOCUMENT, tracker.onUrlCommitted("http://x.invalid/", isReload = false))
        assertEquals(NavigationState.FAILED, tracker.current?.state)
    }

    @Test
    fun lateUrlOfTheAbandonedHttpsAttemptLeavesTheHttpFallbackAlone() {
        tracker.begin(NavigationOrigin.APP, "x.invalid", "https://x.invalid/")
        tracker.onPageStarted("https://x.invalid/")
        val fallback = tracker.begin(NavigationOrigin.APP, "x.invalid", "http://x.invalid/", fellBackToHttp = true)
        assertNull(tracker.onPageFinished("https://x.invalid/"))
        tracker.onUrlCommitted("https://x.invalid/", isReload = false)
        assertEquals(fallback, tracker.current)
    }

    @Test
    fun hashChangeFinishesWithoutTouchingTheSameDocumentTransaction() {
        tracker.onPageStarted("http://127.0.0.1/lab")
        tracker.onUrlCommitted("http://127.0.0.1/lab", isReload = false)
        tracker.onPageFinished("http://127.0.0.1/lab")
        assertEquals(UrlChangeKind.SAME_DOCUMENT, tracker.onUrlCommitted("http://127.0.0.1/lab#top", isReload = false))
        val hashChange = tracker.current
        assertNull(tracker.onPageFinished("http://127.0.0.1/lab#top"))
        assertEquals(hashChange, tracker.current)
    }

    @Test
    fun appBackOverAHashEntryIsHistoryAndItsFinishIsHarmless() {
        tracker.onPageStarted("http://127.0.0.1/lab")
        tracker.onUrlCommitted("http://127.0.0.1/lab", isReload = false)
        tracker.onPageFinished("http://127.0.0.1/lab")
        tracker.onUrlCommitted("http://127.0.0.1/lab#top", isReload = false)
        tracker.expectHistoryTraversal()
        assertEquals(UrlChangeKind.HISTORY, tracker.onUrlCommitted("http://127.0.0.1/lab", isReload = false))
        assertNull(tracker.onPageFinished("http://127.0.0.1/lab"))
        assertEquals(NavigationState.SUCCEEDED, tracker.current?.state)
    }

    @Test
    fun pageHistoryBackIsTheSameDocumentNotHistory() {
        tracker.onPageStarted("http://127.0.0.1/lab")
        tracker.onUrlCommitted("http://127.0.0.1/lab", isReload = false)
        tracker.onPageFinished("http://127.0.0.1/lab")
        tracker.onUrlCommitted("http://127.0.0.1/lab/one", isReload = false)
        assertEquals(UrlChangeKind.SAME_DOCUMENT, tracker.onUrlCommitted("http://127.0.0.1/lab", isReload = false))
    }

    @Test
    fun reloadStartsANewTransactionForTheSameUrl() {
        tracker.onPageStarted("http://127.0.0.1/lab")
        tracker.onUrlCommitted("http://127.0.0.1/lab", isReload = false)
        tracker.onPageFinished("http://127.0.0.1/lab")
        val reloaded = tracker.onPageStarted("http://127.0.0.1/lab")
        assertEquals(UrlChangeKind.RELOAD, tracker.onUrlCommitted("http://127.0.0.1/lab", isReload = true))
        assertEquals(NavigationState.SUCCEEDED, tracker.onPageFinished("http://127.0.0.1/lab")?.state)
        assertEquals(reloaded.id, tracker.current?.id)
    }
}
