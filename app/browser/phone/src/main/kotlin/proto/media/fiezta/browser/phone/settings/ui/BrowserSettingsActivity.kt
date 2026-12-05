package proto.media.fiezta.browser.phone.settings.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.preference.PreferenceFragment
import android.view.MenuItem
import androidx.annotation.StringRes
import androidx.annotation.XmlRes
import androidx.appcompat.app.AppCompatActivity
import proto.media.fiezta.browser.phone.R

open class BrowserSettingsActivity : AppCompatActivity() {

    @XmlRes
    protected open val indexXml: Int = R.xml.settings_browser

    protected open fun createFragment(): PreferenceFragment = BrowserSettingsFragment()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle(intent.getIntExtra(EXTRA_TITLE_RES, R.string.settings))
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            elevation = 0f
        }
        if (savedInstanceState == null) {
            val fragment = createFragment().apply {
                arguments = Bundle().apply { putInt(BrowserSettingsFragment.ARG_SCREEN_XML, intent.getIntExtra(EXTRA_SCREEN_XML, indexXml)) }
            }
            fragmentManager.beginTransaction().replace(android.R.id.content, fragment).commit()
        }
    }

    override fun onStart() {
        super.onStart()
        overridePendingTransition(0, 0)
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(0, 0)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId != android.R.id.home) return super.onOptionsItemSelected(item)
        finish()
        return true
    }

    companion object {
        private const val EXTRA_SCREEN_XML = "extra_screen_xml"
        private const val EXTRA_TITLE_RES = "extra_title_res"

        fun newIntent(context: Context, screen: Class<out BrowserSettingsActivity>, @XmlRes screenXml: Int, @StringRes title: Int): Intent =
            Intent(context, screen)
                .putExtra(EXTRA_SCREEN_XML, screenXml)
                .putExtra(EXTRA_TITLE_RES, title)
    }
}
