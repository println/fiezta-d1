package proto.media.fiezta.browser.phone.plugins.ui

import proto.media.fiezta.browser.settings.BrowserSettings
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import proto.media.fiezta.support.plugins.model.PluginManifest
import proto.media.fiezta.support.plugins.model.PluginOrigin
import proto.media.fiezta.support.plugins.manifest.PluginPlatforms
import proto.media.fiezta.support.plugins.model.Requirement
import proto.media.fiezta.support.plugins.model.FeatureSpec
import proto.media.fiezta.browser.plugins.AppPlugins
import proto.media.fiezta.support.plugins.activation.PluginSource
import proto.media.fiezta.browser.phone.R
import timber.log.Timber

class PluginDetailsPhoneActivity : AppCompatActivity() {

    private lateinit var source: PluginSource

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        source = AppPlugins.source(this)
        val pluginId = intent.getStringExtra(EXTRA_PLUGIN_ID)
        val loaded = source.allKnownPlugins().firstOrNull { it.manifest.id == pluginId }
        if (loaded == null) {
            finish()
            return
        }
        val manifest = loaded.manifest

        setContentView(R.layout.activity_plugin_details)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = ""

        findViewById<TextView>(R.id.plugin_details_name).text = source.text(manifest, PluginManifest.NAME_KEY)
        val originText = if (loaded.origin == PluginOrigin.INSTALLED) R.string.plugins_origin_installed else R.string.plugins_origin_default
        findViewById<TextView>(R.id.plugin_details_origin).text = "${getString(originText)} · v${manifest.version}"

        val fallback = source.isFallback(manifest.id)
        val active = source.stack().any { it.id == manifest.id }
        findViewById<SwitchCompat>(R.id.plugin_details_active).apply {
            isChecked = active
            isEnabled = !fallback
            setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) source.activate(manifest.id) else source.deactivate(manifest.id)
                findViewById<LinearLayout>(R.id.plugin_details_sections).removeAllViews()
                bindFeatures(manifest, isChecked)
            }
        }

        bindFeatures(manifest, active)
        findViewById<View>(R.id.plugin_details_remove).apply {
            visibility = if (fallback) View.GONE else View.VISIBLE
            setOnClickListener { confirmRemove(manifest) }
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        if (item.itemId == android.R.id.home) {
            finish()
            true
        } else {
            super.onOptionsItemSelected(item)
        }

    private fun bindFeatures(manifest: PluginManifest, active: Boolean) {
        val sections = findViewById<LinearLayout>(R.id.plugin_details_sections)
        manifest.features.groupBy { it.placement }.entries
            .sortedWith(compareBy({ firstPageIndex(manifest, it.value.first()) }, { -it.value.first().pages.size }))
            .forEach { (placement, features) ->
                Timber.tag(TAG).d("section $placement -> ${features.map { it.id }}")
                sections.addView(sectionTitle(sections, sectionName(manifest, features.first())))
                features.forEach { sections.addView(featureRow(sections, manifest, placement, it, active)) }
            }
    }

    private fun firstPageIndex(manifest: PluginManifest, feature: FeatureSpec): Int =
        feature.pages.minOfOrNull { page -> manifest.pages.indexOfFirst { it.id == page } } ?: -1

    private fun sectionName(manifest: PluginManifest, feature: FeatureSpec): String =
        if (feature.pages.isEmpty()) {
            getString(R.string.page_plugins_site_wide_section)
        } else {
            val names = feature.pages.map { source.text(manifest, PluginManifest.pageNameKey(it)) }
            if (names.size == 1) names.single()
            else getString(R.string.page_plugins_pages_joined, names.dropLast(1).joinToString(", "), names.last())
        }

    private fun sectionTitle(container: LinearLayout, name: String): View =
        (layoutInflater.inflate(R.layout.item_plugin_page_section, container, false) as TextView).apply { text = name }

    private fun featureRow(container: LinearLayout, manifest: PluginManifest, placement: String, feature: FeatureSpec, active: Boolean): View {
        val row = layoutInflater.inflate(R.layout.item_plugin_feature, container, false)
        row.findViewById<TextView>(R.id.plugin_feature_name).text = source.text(manifest, PluginManifest.featureNameKey(feature.id))
        val detail = row.findViewById<TextView>(R.id.plugin_feature_detail)
        if (feature.requires == Requirement.ADBLOCK) detail.setText(R.string.plugins_requires_ad_block) else detail.visibility = View.GONE
        row.bindPlatforms(PluginPlatforms.of(feature))

        val (key, default) = source.optionKey(manifest.id, placement, feature)
        val available = active && (feature.requires != Requirement.ADBLOCK || BrowserSettings.isAdBlockEnabled(this))
        val checkBox = row.findViewById<CheckBox>(R.id.plugin_feature_enabled)
        checkBox.isChecked = BrowserSettings.isPluginOptionEnabled(this, key, default)
        checkBox.isEnabled = available
        row.isEnabled = available
        if (available) {
            row.setOnClickListener {
                checkBox.toggle()
                BrowserSettings.setPluginOptionEnabled(this, key, checkBox.isChecked)
                Timber.tag(TAG).d("feature ${manifest.id}/$placement/${feature.id} -> ${checkBox.isChecked}")
            }
        }
        return row
    }

    private fun confirmRemove(manifest: PluginManifest) {
        AlertDialog.Builder(this)
            .setTitle(R.string.plugins_delete)
            .setMessage(getString(R.string.plugins_delete_message, source.text(manifest, PluginManifest.NAME_KEY)))
            .setPositiveButton(R.string.plugins_delete) { _, _ ->
                source.remove(manifest.id)
                finish()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    companion object {
        private const val EXTRA_PLUGIN_ID = "plugin_id"
        private const val TAG = "PluginDetails"

        fun intent(context: Context, pluginId: String): Intent =
            Intent(context, PluginDetailsPhoneActivity::class.java).putExtra(EXTRA_PLUGIN_ID, pluginId)
    }
}
