package proto.media.fiezta.browser.car.keyboard.ui

import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import proto.media.hyflex.HyflexBrowser
import proto.media.fiezta.browser.car.keyboard.CarKeyboard

class CarPageKeyboard(
    slot: ViewGroup,
    private val browser: () -> HyflexBrowser,
    private val pageView: () -> View?,
    private val keyboard: CarKeyboard
) {

    private val editText = keyboard.createField(slot.context).apply {
        imeOptions = EditorInfo.IME_ACTION_DONE
        slot.addView(this, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    init {
        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(s: CharSequence, start: Int, before: Int, count: Int) {
                browser().page.enterText(editText.text.toString())
            }

            override fun afterTextChanged(s: Editable) = Unit
        })
        editText.setOnEditorActionListener { _, actionId, event ->
            if (isConfirmAction(actionId, event)) {
                browser().page.sendEnter()
                hide()
            }
            false
        }
    }

    fun show(oldText: String) {
        editText.setText(oldText)
        keyboard.show(editText)
        editText.setSelection(editText.text.length)
        setPageHeight(
            TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, KEYBOARD_PAGE_HEIGHT_DP, editText.resources.displayMetrics).toInt()
        )
        browser().page.scrollActiveElementIntoView()
    }

    fun hide() {
        keyboard.hide()
        setPageHeight(ViewGroup.LayoutParams.MATCH_PARENT)
    }

    private fun setPageHeight(height: Int) {
        val page = pageView() ?: return
        val layoutParams = page.layoutParams
        layoutParams.height = height
        page.layoutParams = layoutParams
    }

    // The head unit keyboard doesn't always send IME_ACTION_DONE: it depends on the
    // imeOptions inferred from the page's field, and some units send only a raw Enter.
    private fun isConfirmAction(actionId: Int, event: KeyEvent?): Boolean =
        actionId in CONFIRM_ACTIONS ||
            (event != null && event.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)

    private companion object {
        const val KEYBOARD_PAGE_HEIGHT_DP = 150f
        val CONFIRM_ACTIONS = setOf(
            EditorInfo.IME_ACTION_DONE,
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_GO,
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_NEXT
        )
    }
}
