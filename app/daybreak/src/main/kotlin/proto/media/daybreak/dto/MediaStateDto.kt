package proto.media.daybreak.dto

data class MediaStateDto(
    val playback: Playback,
    val renderer: RendererDto,
    val track: MediaTrackDto,
    val progress: MediaProgressDto,
    val capabilities: CapabilitiesDto,
    val queue: MediaQueueDto,
    val history: List<HistoryEntryDto>,
    val error: String? = null
) {
    enum class Playback { NONE, CONNECTING, BUFFERING, PLAYING, PAUSED, STOPPED }

    companion object {
        val EMPTY = MediaStateDto(
            playback = Playback.NONE,
            renderer = RendererDto.NONE,
            track = MediaTrackDto.EMPTY,
            progress = MediaProgressDto.NONE,
            capabilities = CapabilitiesDto.NONE,
            queue = MediaQueueDto.EMPTY,
            history = emptyList()
        )
    }
}
