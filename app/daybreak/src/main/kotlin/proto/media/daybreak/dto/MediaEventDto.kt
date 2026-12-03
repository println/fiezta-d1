package proto.media.daybreak.dto

sealed interface MediaEventDto {
    data class StateChanged(val state: MediaStateDto) : MediaEventDto
}
