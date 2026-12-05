package proto.media.fiezta.support.search

interface SearchEngine {
    val id: String
    val name: String
    val icon: ByteArray?

    fun handles(host: String): Boolean

    fun searchUrl(query: String): String

    fun suggestionsUrl(query: String): String?
}
