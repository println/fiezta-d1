package proto.media.daybreak.dto

sealed interface RendererEventDto {
    data class Read(val reading: MediaReadingDto) : RendererEventDto
    data class QueueRead(val queue: MediaQueueDto) : RendererEventDto
    data class AvailabilityChanged(val availability: RendererAvailability) : RendererEventDto
}
