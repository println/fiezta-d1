package proto.media.fiezta.browser

import proto.media.fiezta.browser.api.ObservableValue
import proto.media.fiezta.browser.api.VoiceState

class BrowserVoice internal constructor() {

    val state = ObservableValue(VoiceState.IDLE)

    fun report(state: VoiceState) {
        this.state.value = state
    }
}
