package proto.media.fiezta.app.config.wiring

import android.util.Log
import proto.media.daybreak.contract.MediaLog

object AndroidMediaLog : MediaLog {

    private const val TAG = "Daybreak"

    override fun debug(message: String) {
        Log.d(TAG, message)
    }

    override fun error(message: String, cause: Throwable?) {
        Log.e(TAG, message, cause)
    }
}
