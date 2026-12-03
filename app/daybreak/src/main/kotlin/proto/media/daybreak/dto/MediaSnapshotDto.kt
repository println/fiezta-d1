package proto.media.daybreak.dto

data class MediaSnapshotDto(
    val track: MediaTrackDto,
    val positionMillis: Long,
    val durationMillis: Long,
    val queue: MediaQueueDto
)
