package proto.media.fiezta.app.config.wiring

import proto.media.daybreak.contract.MediaLog
import timber.log.Timber

object AndroidMediaLog : MediaLog {

    private const val TAG = "Daybreak"

    override fun debug(message: String) {
        Timber.tag(TAG).d(message)
    }

    override fun error(message: String, cause: Throwable?) {
        Timber.tag(TAG).e(cause, message)
    }
}
