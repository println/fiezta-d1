package proto.media.fiezta.browser.car.prompts.ui

import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import proto.media.fiezta.browser.car.R
import proto.media.fiezta.browser.car.dialog.ui.CarDialog
import proto.media.fiezta.browser.car.gestures.WheelCommand
import proto.media.fiezta.browser.car.gestures.WheelFocus

class CarConfirmPrompt(
    private val dialog: CarDialog,
    wheelFocus: WheelFocus,
    private val onDismissed: () -> Unit
) {

    class Choice(val text: CharSequence, val icon: Int)

    private val buttons = BUTTON_IDS.map { dialog.findViewById<TextView>(it) }
    private var shownCount = 0
    private var selected = 0
    private var answer: ((Int?) -> Unit)? = null

    init {
        dialog.wheelFocus = wheelFocus
        dialog.onCommand = ::handle
        dialog.onClose = { finish(null) }
        val backDismisses = View.OnKeyListener { _, keyCode, event ->
            if (keyCode != KeyEvent.KEYCODE_BACK) return@OnKeyListener false
            if (event.action == KeyEvent.ACTION_UP) finish(null)
            true
        }
        buttons.forEachIndexed { index, button ->
            button.setOnClickListener { finish(index) }
            button.setOnKeyListener(backDismisses)
            button.setOnFocusChangeListener { _, hasFocus -> if (hasFocus) select(index) }
        }
    }

    fun show(titleText: CharSequence, choices: List<Choice>, selectedChoice: Int, answer: (Int?) -> Unit) {
        finish(null)
        this.answer = answer
        dialog.title = titleText
        shownCount = choices.size
        buttons.forEachIndexed { index, button ->
            val choice = choices.getOrNull(index)
            button.visibility = if (choice != null) View.VISIBLE else View.GONE
            if (choice == null) return@forEachIndexed
            button.text = choice.text
            button.setCompoundDrawablesWithIntrinsicBounds(0, choice.icon, 0, 0)
        }
        dialog.show()
        select(selectedChoice)
        buttons[selectedChoice].requestFocus()
    }

    fun confirm(titleText: CharSequence, cancelText: CharSequence, confirmText: CharSequence, confirmIcon: Int, answer: (Boolean) -> Unit) =
        show(titleText, listOf(Choice(cancelText, R.drawable.ic_car_close), Choice(confirmText, confirmIcon)), 1) { answer(it == 1) }

    private fun handle(command: WheelCommand) {
        when (command) {
            WheelCommand.LEFT -> select(selected - 1)
            WheelCommand.RIGHT -> select(selected + 1)
            WheelCommand.COMMIT -> finish(selected)
            WheelCommand.SHORTCUT1, WheelCommand.SHORTCUT2 -> Unit
        }
    }

    private fun select(index: Int) {
        selected = index.coerceIn(0, shownCount - 1)
        buttons.forEachIndexed { i, button -> button.isActivated = i == selected }
    }

    private fun finish(choice: Int?) {
        if (!dialog.isOpen) return
        val pending = answer
        answer = null
        dialog.hide()
        onDismissed()
        pending?.invoke(choice)
    }

    private companion object {
        val BUTTON_IDS = listOf(R.id.confirm_prompt_choice_0, R.id.confirm_prompt_choice_1, R.id.confirm_prompt_choice_2)
    }
}
