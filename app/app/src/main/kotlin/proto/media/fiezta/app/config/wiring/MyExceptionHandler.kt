package proto.media.fiezta.app.config.wiring

import timber.log.Timber

class MyExceptionHandler : Thread.UncaughtExceptionHandler {
    private val previous: Thread.UncaughtExceptionHandler? = Thread.getDefaultUncaughtExceptionHandler()

    override fun uncaughtException(thread: Thread, ex: Throwable) {
        Timber.tag(TAG).e(ex, "Uncaught exception in ${thread.name}")
        previous?.uncaughtException(thread, ex)
    }

    companion object {
        private const val TAG = "FieztaCrash"
    }
}
