package proto.media.fiezta.browser.car.settings.ui

import android.content.Context
import android.util.AttributeSet
import android.widget.Button

class CarSettingsTile(context: Context, attrs: AttributeSet?) : Button(context, attrs) {

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        centerContent(height)
    }

    private fun centerContent(height: Int) {
        val icon = compoundDrawables[1]?.bounds?.height() ?: 0
        val label = if (text.isNullOrEmpty()) 0 else compoundDrawablePadding + lineHeight
        setPadding(paddingLeft, ((height - icon - label) / 2).coerceAtLeast(0), paddingRight, 0)
    }
}
