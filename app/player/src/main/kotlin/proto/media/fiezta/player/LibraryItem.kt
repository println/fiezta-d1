package proto.media.fiezta.player

data class LibraryItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String
)

data class PlayerLibrary(
    val home: List<LibraryItem>,
    val playlist: List<LibraryItem>,
    val history: List<LibraryItem>
) {
    companion object {
        val EMPTY = PlayerLibrary(emptyList(), emptyList(), emptyList())
    }
}
