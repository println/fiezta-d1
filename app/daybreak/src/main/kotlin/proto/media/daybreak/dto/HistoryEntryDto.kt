package proto.media.daybreak.dto

data class HistoryEntryDto(
    val uri: String,
    val track: MediaTrackDto,
    val durationMillis: Long,
    val playedAtMillis: Long
)
