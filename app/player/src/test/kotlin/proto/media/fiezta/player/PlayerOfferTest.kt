package proto.media.fiezta.player

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.fiezta.player.PlayerOffer.PlayRequest

class PlayerOfferTest {

    private val restored = NowPlaying.NOTHING.copy(state = NowPlaying.State.PAUSED, title = "Jenifer", positionMillis = 68_000)
    private val latest = LibraryItem("history:https://youtube.com/watch?v=1", "Tiny Desk", "NPR", "")
    private val older = LibraryItem("history:https://youtube.com/watch?v=2", "Older", "", "")

    @Test
    fun `a track in progress is offered`() {
        assertEquals(PlayerOffer.InProgress(restored), PlayerOffer.of(restored, listOf(latest, older)))
    }

    @Test
    fun `with nothing in progress the latest history item is offered`() {
        assertEquals(PlayerOffer.FromHistory(latest), PlayerOffer.of(NowPlaying.NOTHING, listOf(latest, older)))
    }

    @Test
    fun `with nothing in progress and no history nothing is offered`() {
        assertEquals(PlayerOffer.Nothing, PlayerOffer.of(NowPlaying.NOTHING, emptyList()))
    }

    @Test
    fun `play continues what is in progress`() {
        assertEquals(PlayRequest.Continue, PlayerOffer.of(restored, listOf(latest)).playRequest())
    }

    @Test
    fun `play opens the offered history item`() {
        assertEquals(
            PlayRequest.OpenLibraryItem("history:https://youtube.com/watch?v=1"),
            PlayerOffer.of(NowPlaying.NOTHING, listOf(latest)).playRequest()
        )
    }

    @Test
    fun `play with nothing offered requests nothing`() {
        assertEquals(PlayRequest.None, PlayerOffer.of(NowPlaying.NOTHING, emptyList()).playRequest())
    }
}
