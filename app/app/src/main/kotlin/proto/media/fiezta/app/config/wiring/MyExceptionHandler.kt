package proto.media.fiezta.app.config.wiring

import android.util.Log

class MyExceptionHandler : Thread.UncaughtExceptionHandler {
    private val previous: Thread.UncaughtExceptionHandler? = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, ex: Throwable) {
        Log.e(TAG, "Uncaught exception in ${thread.name}", ex)
        previous?.uncaughtException(thread, ex)
    }

    companion object {
        private const val TAG = "FieztaCrash"
    }
}
