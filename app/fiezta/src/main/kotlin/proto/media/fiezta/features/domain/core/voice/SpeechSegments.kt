package proto.media.fiezta.features.domain.core.voice

class SpeechSegments {

    private var delivered = false

    fun onSegment(candidates: List<String>): List<String>? {
        if (delivered) return null
        val heard = candidates.filter { it.isNotBlank() }
        if (heard.isEmpty()) return null
        delivered = true
        return heard
    }

    fun endedWithoutSpeech(): Boolean = !delivered
}
