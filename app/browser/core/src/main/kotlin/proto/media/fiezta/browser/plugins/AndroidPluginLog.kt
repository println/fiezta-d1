package proto.media.fiezta.browser.plugins

import proto.media.fiezta.support.plugins.contract.PluginLog
import timber.log.Timber

class AndroidPluginLog(private val tag: String) : PluginLog {

    override fun debug(message: String) {
        Timber.tag(tag).d(message)
    }

    override fun warn(message: String, cause: Throwable?) {
        Timber.tag(tag).w(cause, message)
    }
}
