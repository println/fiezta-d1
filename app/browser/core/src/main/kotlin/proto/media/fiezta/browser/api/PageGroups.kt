package proto.media.fiezta.browser.api

enum class AspectRatio { CONTAIN, FILL, COVER }

enum class PageDevice { MOBILE, DESKTOP }

enum class VoiceState { IDLE, LISTENING, PROCESSING }

interface PageZoom {
    val percent: ObservableValue<Int>
    fun set(percent: Int)
}

interface PageAspectRatio {
    val value: ObservableValue<AspectRatio?>
    fun set(ratio: AspectRatio)
    fun reapply()
}

interface PageKeyboard {
    val field: ObservableValue<String?>
    fun enterText(text: String)
    fun enter()
    fun scrollFieldIntoView()
}

class PageExtensions(
    val zoom: PageZoom? = null,
    val aspectRatio: PageAspectRatio? = null
)
