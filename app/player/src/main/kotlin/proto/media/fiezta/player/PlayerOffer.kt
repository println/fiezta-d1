package proto.media.fiezta.player

sealed interface PlayerOffer {

    data class InProgress(val nowPlaying: NowPlaying) : PlayerOffer

    data class FromHistory(val item: LibraryItem) : PlayerOffer

    data object Nothing : PlayerOffer

    sealed interface PlayRequest {
        data object Continue : PlayRequest
        data class OpenLibraryItem(val id: String) : PlayRequest
        data object None : PlayRequest
    }

    fun playRequest(): PlayRequest = when (this) {
        is InProgress -> PlayRequest.Continue
        is FromHistory -> PlayRequest.OpenLibraryItem(item.id)
        Nothing -> PlayRequest.None
    }

    companion object {
        fun of(nowPlaying: NowPlaying, history: List<LibraryItem>): PlayerOffer {
            if (nowPlaying.title.isNotEmpty()) return InProgress(nowPlaying)
            val latest = history.firstOrNull() ?: return Nothing
            return FromHistory(latest)
        }
    }
}
