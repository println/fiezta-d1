package proto.media.fiezta.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerHistoryTest {

    private fun item(uri: String, title: String, artist: String = "Artist") = LibraryItem("history:$uri", title, artist, "")

    @Test
    fun `the same song under two urls is shown once, the newest`() {
        val newest = item("https://m.youtube.com/watch?v=D2rG7pXd2LY&index=12", "Jenifer", "Gabriel Diniz")
        val older = item("https://m.youtube.com/watch?v=D2rG7pXd2LY&index=11", "Jenifer", "Gabriel Diniz")

        assertEquals(listOf(newest), PlayerHistory.shown(listOf(newest, older)))
    }

    @Test
    fun `the same title by another artist is another song`() {
        val one = item("https://a", "Flash", "Hugo e Guilherme")
        val other = item("https://b", "Flash", "Queen")

        assertEquals(listOf(one, other), PlayerHistory.shown(listOf(one, other)))
    }

    @Test
    fun `only the recent songs are shown, counted after removing repeats`() {
        val repeated = (1..5).map { item("https://r$it", "Repeated") }
        val others = (1..30).map { item("https://u$it", "Song $it") }

        val shown = PlayerHistory.shown(repeated + others)

        assertEquals(PlayerHistory.SHOWN_ITEMS, shown.size)
        assertEquals(1, shown.count { it.title == "Repeated" })
    }
}
