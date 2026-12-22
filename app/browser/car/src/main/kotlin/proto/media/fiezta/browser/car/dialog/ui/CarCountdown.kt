package proto.media.fiezta.browser.car.dialog.ui

import android.view.View
import android.view.animation.LinearInterpolator

class CarCountdown(private val bar: View, private val durationMillis: Long, private val onFinished: () -> Unit) {

    private val finish = Runnable { onFinished() }

    fun restart() {
        bar.removeCallbacks(finish)
        bar.postDelayed(finish, durationMillis)
        bar.animate().cancel()
        bar.post { bar.pivotX = bar.width.toFloat() }
        bar.scaleX = 1f
        bar.animate().scaleX(0f).setDuration(durationMillis).setInterpolator(LinearInterpolator()).start()
    }

    fun cancel() {
        bar.removeCallbacks(finish)
        bar.animate().cancel()
    }
}
