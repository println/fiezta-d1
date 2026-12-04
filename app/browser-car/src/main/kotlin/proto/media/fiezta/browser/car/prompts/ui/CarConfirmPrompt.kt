package proto.media.fiezta.browser.car.prompts.ui

import proto.media.fiezta.browser.car.R

import android.view.KeyEvent
import android.view.View
import android.widget.TextView

class CarConfirmPrompt(
    private val prompt: View,
    private val onDismissed: () -> Unit
) {

    private val title = prompt.findViewById<TextView>(R.id.confirm_prompt_title)
    private val confirmButton = prompt.findViewById<TextView>(R.id.confirm_prompt_confirm)
    private val cancelButton = prompt.findViewById<View>(R.id.confirm_prompt_cancel)
    private var answer: ((Boolean) -> Unit)? = null

    init {
        cancelButton.setOnClickListener { finish(false) }
        confirmButton.setOnClickListener { finish(true) }
        val backCancels = View.OnKeyListener { _, keyCode, event ->
            if (keyCode != KeyEvent.KEYCODE_BACK) return@OnKeyListener false
            if (event.action == KeyEvent.ACTION_UP) finish(false)
            true
        }
        listOf(confirmButton, cancelButton).forEach { button ->
            button.setOnKeyListener(backCancels)
            button.setOnFocusChangeListener { focused, hasFocus -> focused.isActivated = hasFocus }
        }
    }

    private val isShown: Boolean
        get() = prompt.visibility == View.VISIBLE

    fun show(titleText: CharSequence, confirmText: CharSequence, confirmIcon: Int, answer: (Boolean) -> Unit) {
        finish(false)
        this.answer = answer
        title.text = titleText
        confirmButton.text = confirmText
        confirmButton.setCompoundDrawablesWithIntrinsicBounds(0, confirmIcon, 0, 0)
        prompt.visibility = View.VISIBLE
        prompt.bringToFront()
        cancelButton.isActivated = false
        confirmButton.isActivated = true
        confirmButton.requestFocus()
    }

    private fun finish(confirmed: Boolean) {
        if (!isShown) return
        val pending = answer
        answer = null
        prompt.visibility = View.GONE
        onDismissed()
        pending?.invoke(confirmed)
    }
}
