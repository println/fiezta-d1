package proto.media.fiezta.browser.car.projection

import android.content.Context
import com.google.android.apps.auto.sdk.CarActivity
import proto.media.fiezta.browser.car.keyboard.CarKeyboard

class CarScreen(context: Context) {

    private val activity = context as CarActivity

    fun ignoreConfigChanges(flags: Int) = activity.setIgnoreConfigChanges(flags)

    fun hideAppHeader() = activity.carUiController.statusBarController.hideAppHeader()

    fun hideConnectivityLevel() = activity.carUiController.statusBarController.hideConnectivityLevel()

    fun keyboard(): CarKeyboard = SdkCarKeyboard(activity)
}
