package proto.media.fiezta.support.search

import kotlin.io.encoding.Base64

internal object ImageData {

    private val DATA_URI = Regex("^data:image/(png|jpeg|webp);base64,(.+)$", RegexOption.DOT_MATCHES_ALL)

    fun decode(image: String): ByteArray {
        val match = DATA_URI.find(image.trim()) ?: throw InvalidSearchEngineException("Image must be a base64 data URI")
        return Base64.decode(match.groupValues[2].filterNot { it.isWhitespace() })
    }
}
