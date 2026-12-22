package proto.media.fiezta.browser.car.projection

import android.content.Context
import android.widget.EditText
import com.google.android.apps.auto.sdk.CarActivity
import proto.media.fiezta.browser.car.keyboard.CarKeyboard

class SdkCarKeyboard(private val activity: CarActivity) : CarKeyboard {

    override fun createField(context: Context): EditText = CarEditText(context, null)

    override fun show(field: EditText) = activity.a().startInput(field as CarEditText)

    override fun hide() = activity.a().stopInput()
}
