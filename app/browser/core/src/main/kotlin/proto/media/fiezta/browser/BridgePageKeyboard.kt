package proto.media.fiezta.browser

import proto.media.fiezta.browser.api.ObservableValue
import proto.media.fiezta.browser.api.PageKeyboard
import proto.media.hyflex.HyflexBrowser

internal class BridgePageKeyboard(private val hyflex: HyflexBrowser) : PageKeyboard {

    override val field = ObservableValue<String?>(null)

    override fun enterText(text: String) = hyflex.page.enterText(text)

    override fun enter() = hyflex.page.sendEnter()

    override fun scrollFieldIntoView() = hyflex.page.scrollActiveElementIntoView()
}
