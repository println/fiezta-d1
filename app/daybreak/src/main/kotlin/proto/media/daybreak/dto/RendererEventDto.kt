package proto.media.daybreak.dto

sealed interface RendererEventDto {
    data class Read(val reading: MediaReadingDto, val commandId: String? = null) : RendererEventDto
    data class QueueRead(val queue: MediaQueueDto) : RendererEventDto
    data class AvailabilityChanged(val availability: RendererAvailability) : RendererEventDto
    data class Failed(val message: String) : RendererEventDto
}
