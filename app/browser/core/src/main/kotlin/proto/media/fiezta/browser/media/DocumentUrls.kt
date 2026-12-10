package proto.media.fiezta.browser.media

internal class DocumentUrls(private val capacity: Int = 8) {

    private val urls = LinkedHashMap<String, String>()

    fun record(documentId: String, url: String?) {
        if (url == null) return
        urls.remove(documentId)
        urls[documentId] = url
        if (urls.size > capacity) urls.remove(urls.keys.first())
    }

    fun of(documentId: String): String? = urls[documentId]
}
