package proto.media.fiezta.player

object PlayerHistory {

    const val SHOWN_ITEMS = 20

    fun shown(history: List<LibraryItem>): List<LibraryItem> =
        history.distinctBy { it.title to it.subtitle }.take(SHOWN_ITEMS)
}
