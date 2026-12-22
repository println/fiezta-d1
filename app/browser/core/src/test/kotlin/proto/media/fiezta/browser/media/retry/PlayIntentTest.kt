package proto.media.fiezta.browser.media.retry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import proto.media.hyflex.api.MediaPlayback
import proto.media.hyflex.api.MediaPresence

class PlayIntentTest {

    private val intent = PlayIntent().apply {
        start("player:1")
        onDocumentCommitted("doc-2")
    }

    private fun media(playback: MediaPlayback, documentId: String = "doc-2", presence: MediaPresence = MediaPresence.VIDEO) =
        intent.onMedia(documentId, presence, playback)

    @Test
    fun mediaThatStartsPlayingIsConfirmedWithoutRetry() {
        assertEquals(PlayStep.WAIT, media(MediaPlayback.BUFFERING))
        assertEquals(PlayStep.CONFIRMED, media(MediaPlayback.PLAYING))
        assertFalse(intent.isActive)
    }

    @Test
    fun mediaPausedByThePageGetsAPlay() {
        assertEquals(PlayStep.PLAY, media(MediaPlayback.PAUSED))
    }

    @Test
    fun theNextStepWaitsForTheAttemptToEnd() {
        media(MediaPlayback.PAUSED)
        assertEquals(PlayStep.WAIT, media(MediaPlayback.PAUSED))
    }

    @Test
    fun aPlayThatFailsReloadsThePageAndTriesOnceMoreBeforeGivingUp() {
        assertEquals(PlayStep.PLAY, media(MediaPlayback.PAUSED))
        intent.onAttemptEnded("player:1")
        assertEquals(PlayStep.RELOAD, media(MediaPlayback.PAUSED))
        intent.onDocumentCommitted("doc-3")
        assertEquals(PlayStep.PLAY, media(MediaPlayback.PAUSED, documentId = "doc-3"))
        intent.onAttemptEnded("player:1")
        assertEquals(PlayStep.GIVE_UP, media(MediaPlayback.PAUSED, documentId = "doc-3"))
        assertFalse(intent.isActive)
    }

    @Test
    fun theReloadedPageThatPlaysConfirmsTheIntent() {
        media(MediaPlayback.PAUSED)
        intent.onAttemptEnded("player:1")
        media(MediaPlayback.PAUSED)
        intent.onDocumentCommitted("doc-3")
        assertEquals(PlayStep.CONFIRMED, media(MediaPlayback.PLAYING, documentId = "doc-3"))
    }

    @Test
    fun mediaOfThePreviousDocumentIsIgnored() {
        assertEquals(PlayStep.WAIT, media(MediaPlayback.PAUSED, documentId = "doc-1"))
    }

    @Test
    fun nothingHappensBeforeTheNewDocumentCommits() {
        val fresh = PlayIntent().apply { start("player:2") }
        assertEquals(PlayStep.WAIT, fresh.onMedia("doc-1", MediaPresence.VIDEO, MediaPlayback.PAUSED))
    }

    @Test
    fun aRedirectMovesTheIntentToTheLatestDocument() {
        intent.onDocumentCommitted("doc-3")
        assertEquals(PlayStep.WAIT, media(MediaPlayback.PAUSED))
        assertEquals(PlayStep.PLAY, media(MediaPlayback.PAUSED, documentId = "doc-3"))
    }

    @Test
    fun aPageWithoutMediaIsNotRetried() {
        assertEquals(PlayStep.WAIT, media(MediaPlayback.IDLE, presence = MediaPresence.NONE))
    }

    @Test
    fun aCancelledIntentStopsActing() {
        intent.cancel()
        assertEquals(PlayStep.WAIT, media(MediaPlayback.PAUSED))
    }

    @Test
    fun aLoadThatStallsClimbsTheSameLadder() {
        assertEquals(PlayStep.WAIT, media(MediaPlayback.LOADING))
        assertEquals(PlayStep.PLAY, intent.onStalled())
        assertEquals(PlayStep.RELOAD, intent.onStalled())
        intent.onDocumentCommitted("doc-3")
        assertEquals(PlayStep.PLAY, intent.onStalled())
        assertEquals(PlayStep.GIVE_UP, intent.onStalled())
        assertFalse(intent.isActive)
    }

    @Test
    fun aStallAfterTheIntentEndedDoesNothing() {
        media(MediaPlayback.PLAYING)
        assertEquals(PlayStep.WAIT, intent.onStalled())
    }
}
