package proto.media.fiezta.app.config.wiring

import android.util.Log
import timber.log.Timber

class WarningsOnlyTree : Timber.DebugTree() {

    override fun isLoggable(tag: String?, priority: Int) = priority >= Log.WARN
}
