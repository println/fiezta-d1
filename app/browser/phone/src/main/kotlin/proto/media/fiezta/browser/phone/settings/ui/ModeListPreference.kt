package proto.media.fiezta.browser.phone.settings.ui

import android.content.Context
import android.content.SharedPreferences
import android.preference.Preference
import android.preference.PreferenceManager
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.TextView
import androidx.annotation.StringRes
import proto.media.fiezta.browser.phone.R
import proto.media.fiezta.browser.settings.BrowserSettings

abstract class ModeListPreference(context: Context, attrs: AttributeSet?) : Preference(context, attrs) {

    class Mode(
        val value: String,
        @StringRes val name: Int,
        @StringRes val description: Int,
        val isDefault: Boolean,
        @StringRes val section: Int? = null
    )

    protected abstract val modes: List<Mode>

    private val refresher = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key in BrowserSettings.ENHANCEMENT_KEYS) notifyChanged()
    }

    init {
        layoutResource = R.layout.preference_mode_list
    }

    protected open fun bindPreview(preview: ImageView, selected: String) = Unit

    override fun onAttachedToHierarchy(preferenceManager: PreferenceManager) {
        super.onAttachedToHierarchy(preferenceManager)
        sharedPreferences.registerOnSharedPreferenceChangeListener(refresher)
    }

    override fun onPrepareForRemoval() {
        sharedPreferences.unregisterOnSharedPreferenceChangeListener(refresher)
        super.onPrepareForRemoval()
    }

    override fun onBindView(view: View) {
        super.onBindView(view)
        val defaultValue = modes.first { it.isDefault }.value
        val selected = getPersistedString(defaultValue).takeIf { stored -> modes.any { it.value == stored } } ?: defaultValue
        bindPreview(view.findViewById(R.id.mode_preview), selected)
        val rows = view.findViewById<LinearLayout>(R.id.mode_rows)
        rows.removeAllViews()
        modes.forEachIndexed { index, mode ->
            if (mode.section != null && mode.section != modes.getOrNull(index - 1)?.section) rows.addView(sectionHeader(rows, mode.section))
            rows.addView(row(rows, mode, mode.value == selected))
        }
    }

    private fun sectionHeader(parent: LinearLayout, @StringRes title: Int): View =
        LayoutInflater.from(context).inflate(R.layout.preference_mode_section, parent, false).apply {
            (this as TextView).setText(title)
        }

    private fun row(parent: LinearLayout, mode: Mode, checked: Boolean): View =
        LayoutInflater.from(context).inflate(R.layout.preference_mode_row, parent, false).apply {
            findViewById<RadioButton>(R.id.mode_radio).isChecked = checked
            findViewById<TextView>(R.id.mode_name).setText(mode.name)
            findViewById<TextView>(R.id.mode_description).setText(mode.description)
            findViewById<View>(R.id.mode_default).visibility = if (mode.isDefault) View.VISIBLE else View.GONE
            setOnClickListener { persistString(mode.value) }
        }
}
