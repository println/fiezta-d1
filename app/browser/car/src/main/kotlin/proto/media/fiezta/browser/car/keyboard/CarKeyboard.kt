package proto.media.fiezta.browser.car.keyboard

import android.content.Context
import android.widget.EditText

interface CarKeyboard {
    fun createField(context: Context): EditText
    fun show(field: EditText)
    fun hide()
}
