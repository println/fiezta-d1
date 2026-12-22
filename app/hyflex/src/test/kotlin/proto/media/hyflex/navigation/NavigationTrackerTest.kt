package proto.media.hyflex.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationTrackerTest {

    private val tracker = NavigationTracker()

    @Test
    fun redirectsAccumulateInTheChain() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        tracker.redirect("https://b.com/")
        val transaction = tracker.redirect("https://c.com/")
        assertEquals(listOf("https://b.com/", "https://c.com/"), transaction?.redirects)
        assertEquals("https://c.com/", transaction?.currentUrl)
        assertTrue(transaction!!.involves("https://a.com"))
    }

    @Test
    fun beginningANewNavigationAbortsThePreviousOne() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        tracker.begin(NavigationOrigin.APP, "b.com", "https://b.com/")
        assertNull(tracker.mainFrameFailure("https://a.com/"))
        assertEquals(NavigationState.PENDING, tracker.current?.state)
    }

    @Test
    fun errorOfAReplacedNavigationIsIgnored() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        tracker.begin(NavigationOrigin.APP, "b.com", "https://b.com/")
        assertNull(tracker.strictFailure("https://a.com/"))
    }

    @Test
    fun strictFailureRejectsUrlsOutsideTheChain() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        assertNull(tracker.strictFailure("https://iframe.example/"))
        assertEquals(NavigationState.PENDING, tracker.current?.state)
    }

    @Test
    fun mainFrameFailureAcceptsUnreportedRedirectTarget() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        assertNotNull(tracker.mainFrameFailure("https://elsewhere.example/"))
        assertEquals(NavigationState.FAILED, tracker.current?.state)
    }

    @Test
    fun pageStartedForTheRequestedUrlCommitsTheSameTransaction() {
        val begun = tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com")
        val started = tracker.onPageStarted("https://a.com/")
        assertEquals(begun.id, started.id)
        assertEquals(NavigationState.COMMITTED, started.state)
    }

    @Test
    fun pageStartedForUnknownUrlCreatesPageTransaction() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        val started = tracker.onPageStarted("https://other.com/")
        assertEquals(NavigationOrigin.PAGE, started.origin)
    }

    @Test
    fun pageFinishedSucceedsACommittedTransaction() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        tracker.onPageStarted("https://a.com/")
        assertEquals(NavigationState.SUCCEEDED, tracker.onPageFinished("https://a.com/")?.state)
    }

    @Test
    fun pageFinishedDoesNothingAfterFailure() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        tracker.mainFrameFailure("https://a.com/")
        assertNull(tracker.onPageFinished("https://a.com/"))
    }

    @Test
    fun normalizeAddsPathAndDropsFragment() {
        assertEquals("https://a.com/", NavigationTransaction.normalize("https://a.com#top"))
        assertEquals("https://a.com/?q=1", NavigationTransaction.normalize("https://a.com?q=1"))
    }

    @Test
    fun pageStartedDoesNotCountAsPaintedDocument() {
        tracker.begin(NavigationOrigin.APP, "example.com", "https://example.com/")
        tracker.onPageStarted("https://example.com/")

        assertFalse(tracker.current!!.documentCommitted)

        tracker.onContentPainted("https://example.com/")

        assertTrue(tracker.current!!.documentCommitted)
    }

    @Test
    fun urlCommittedByTheLoadingDocumentIsANewDocument() {
        tracker.begin(NavigationOrigin.APP, "a.com", "https://a.com/")
        tracker.onPageStarted("https://a.com/")
        assertEquals(UrlChangeKind.NEW_DOCUMENT, tracker.onUrlCommitted("https://a.com/", isReload = false))
        assertFalse(tracker.current!!.sameDocument)
    }

    @Test
    fun urlChangedAfterTheLoadFinishedIsTheSameDocument() {
        tracker.onPageStarted("https://a.com/")
        tracker.onPageFinished("https://a.com/")
        assertEquals(UrlChangeKind.SAME_DOCUMENT, tracker.onUrlCommitted("https://a.com/shorts/1", isReload = false))
        val transaction = tracker.current!!
        assertTrue(transaction.sameDocument)
        assertEquals(NavigationState.SUCCEEDED, transaction.state)
        assertEquals("https://a.com/shorts/1", transaction.currentUrl)
    }

    @Test
    fun sameDocumentChangeIsNeverRecovered() {
        tracker.onPageStarted("https://a.com/")
        tracker.onPageFinished("https://a.com/")
        tracker.onUrlCommitted("https://a.com/shorts/1", isReload = false)
        assertNull(tracker.mainFrameFailure("https://a.com/shorts/1"))
    }

    @Test
    fun requestedTraversalIsHistoryOnlyOnce() {
        tracker.onPageStarted("https://a.com/")
        tracker.onPageFinished("https://a.com/")
        tracker.expectHistoryTraversal()
        assertEquals(UrlChangeKind.HISTORY, tracker.onUrlCommitted("https://a.com/x", isReload = false))
        assertEquals(NavigationOrigin.HISTORY, tracker.current?.origin)
        assertEquals(UrlChangeKind.SAME_DOCUMENT, tracker.onUrlCommitted("https://a.com/y", isReload = false))
    }

    @Test
    fun reloadIsReportedAsReloadWithoutANewTransaction() {
        tracker.onPageStarted("https://a.com/")
        val before = tracker.current!!.id
        assertEquals(UrlChangeKind.RELOAD, tracker.onUrlCommitted("https://a.com/", isReload = true))
        assertEquals(before, tracker.current?.id)
    }

    @Test
    fun sameDocumentChangeDoesNotAbortANavigationInFlight() {
        tracker.begin(NavigationOrigin.APP, "b.com", "https://b.com/")
        assertEquals(UrlChangeKind.SAME_DOCUMENT, tracker.onUrlCommitted("https://a.com/x", isReload = false))
        assertEquals(NavigationState.PENDING, tracker.current?.state)
        assertEquals(NavigationOrigin.APP, tracker.current?.origin)
    }

    @Test
    fun urlOfAFailedNavigationReportedLateIsStillItsNewDocument() {
        tracker.begin(NavigationOrigin.APP, "x.invalid", "https://x.invalid/")
        tracker.onPageStarted("https://x.invalid/")
        tracker.mainFrameFailure("https://x.invalid/")
        assertEquals(UrlChangeKind.NEW_DOCUMENT, tracker.onUrlCommitted("https://x.invalid/", isReload = false))
        assertEquals(NavigationState.FAILED, tracker.current?.state)
    }

    @Test
    fun hashChangeAfterTheDocumentCommittedIsTheSameDocument() {
        tracker.onPageStarted("https://a.com/")
        tracker.onUrlCommitted("https://a.com/", isReload = false)
        tracker.onPageFinished("https://a.com/")
        assertEquals(UrlChangeKind.SAME_DOCUMENT, tracker.onUrlCommitted("https://a.com/#top", isReload = false))
    }
}
