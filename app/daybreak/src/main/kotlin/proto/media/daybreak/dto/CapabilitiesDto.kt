package proto.media.daybreak.dto

data class CapabilitiesDto(val allowed: Set<MediaAction>) {

    operator fun contains(action: MediaAction): Boolean = action in allowed

    companion object {
        val NONE = CapabilitiesDto(emptySet())
    }
}
