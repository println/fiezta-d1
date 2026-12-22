package proto.media.fiezta.browser.phone.siteinfo.ui
import android.app.AlertDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.webkit.WebStorage
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.SwitchCompat
import com.google.android.material.bottomsheet.BottomSheetDialog
import proto.media.fiezta.browser.sitedata.BrowserStorageUtils
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.fiezta.browser.sitedata.SiteDataStore
import proto.media.fiezta.browser.permissions.SitePermission
import proto.media.hyflex.navigation.HostName
import proto.media.hyflex.scripts.PageScripts
import kotlin.math.abs
import proto.media.fiezta.browser.phone.R
import timber.log.Timber

object SiteInfoPopup {

    fun show(
        context: Context,
        url: String?,
        favicon: Bitmap?,
        blockedCount: Int,
        pageScripts: PageScripts,
        onSiteSettingsChanged: () -> Unit
    ) {
        val dialog = BottomSheetDialog(context)
        val content = LayoutInflater.from(context).inflate(R.layout.popup_site_info, null)
        dialog.setContentView(content)

        val uri = if (url != null) Uri.parse(url) else null
        val host = uri?.host ?: url
        val secure = uri != null && "https".equals(uri.scheme, ignoreCase = true)
        val storageHost = HostName.of(url) ?: host

        content.findViewById<TextView>(R.id.site_info_host).text = host

        val faviconView = content.findViewById<ImageView>(R.id.site_info_favicon)
        if (favicon != null) {
            faviconView.setImageBitmap(favicon)
        } else {
            faviconView.setImageDrawable(letterTile(host))
        }

        val connectionText = content.findViewById<TextView>(R.id.site_info_connection)
        connectionText.setText(
            if (secure) R.string.browser_connection_secure else R.string.browser_connection_insecure
        )
        content.findViewById<ImageView>(R.id.site_info_connection_icon).setImageDrawable(
            AppCompatResources.getDrawable(
                context,
                if (secure) R.drawable.mozac_ic_shield else R.drawable.mozac_ic_shield_disabled
            )
        )

        content.findViewById<View>(R.id.site_info_connection_row).setOnClickListener { v ->
            AlertDialog.Builder(v.context, R.style.DialogStyle)
                .setTitle(connectionText.text)
                .setMessage(secureDetails(v.context, secure))
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }

        val adBlockSwitch = content.findViewById<SwitchCompat>(R.id.site_info_adblock_switch)
        val adBlockSummary = content.findViewById<TextView>(R.id.site_info_adblock_summary)
        val adBlockIcon = content.findViewById<ImageView>(R.id.site_info_adblock_icon)
        val adBlockOn = SettingsStorage.isAdBlockEnabledForHost(context, storageHost)
        adBlockSwitch.isChecked = adBlockOn
        adBlockSummary.setText(if (adBlockOn) R.string.browser_adblock_on else R.string.browser_adblock_off)
        adBlockIcon.setImageDrawable(
            AppCompatResources.getDrawable(
                context,
                if (adBlockOn) R.drawable.mozac_ic_shield_checkmark_24 else R.drawable.mozac_ic_shield_cross_24
            )
        )
        adBlockSwitch.setOnCheckedChangeListener { buttonView, isChecked ->
            Timber.tag(TAG).d("ad block for $storageHost -> $isChecked")
            SettingsStorage.setAdBlockOverride(buttonView.context, storageHost, isChecked)
            adBlockSummary.setText(if (isChecked) R.string.browser_adblock_on else R.string.browser_adblock_off)
            adBlockIcon.setImageDrawable(
                AppCompatResources.getDrawable(
                    buttonView.context,
                    if (isChecked) R.drawable.mozac_ic_shield_checkmark_24 else R.drawable.mozac_ic_shield_cross_24
                )
            )
            onSiteSettingsChanged()
        }

        bindPermissions(content, storageHost, onSiteSettingsChanged)

        val blockedCountView = content.findViewById<TextView>(R.id.site_info_blocked_count)
        val blockedLabelView = content.findViewById<TextView>(R.id.site_info_blocked_label)
        blockedCountView.text = blockedCount.toString()
        blockedLabelView.text = if (blockedCount == 0)
            context.getString(R.string.browser_blocked_count_label_zero)
        else
            context.resources.getQuantityString(R.plurals.browser_blocked_count_label, blockedCount)

        bindData(content, storageHost, pageScripts, dialog)

        dialog.show()
    }

    private val PERMISSION_CHOICES = listOf(SitePermission.DENIED, SitePermission.ASK, SitePermission.ALLOWED)

    private fun bindPermissions(content: View, host: String?, onChanged: () -> Unit) {
        val context = content.context
        bindSubPage(content, R.id.site_info_permissions_row, R.string.browser_permissions_title, R.id.site_info_permissions_list)

        val summary = content.findViewById<TextView>(R.id.site_info_microphone_summary)
        summary.setText(labelOf(SettingsStorage.microphonePermission(context, host)))
        content.findViewById<View>(R.id.site_info_microphone_row).setOnClickListener {
            val current = SettingsStorage.microphonePermission(context, host)
            AlertDialog.Builder(context, R.style.DialogStyle)
                .setTitle(R.string.browser_microphone_title)
                .setSingleChoiceItems(
                    PERMISSION_CHOICES.map { context.getString(labelOf(it)) }.toTypedArray(),
                    PERMISSION_CHOICES.indexOf(current)
                ) { choice, index ->
                    val chosen = PERMISSION_CHOICES[index]
                    Timber.tag(TAG).d("microphone for $host -> $chosen")
                    SettingsStorage.setMicrophonePermission(context, host, chosen)
                    summary.setText(labelOf(chosen))
                    onChanged()
                    choice.dismiss()
                }
                .show()
        }
    }

    private fun bindData(content: View, host: String?, pageScripts: PageScripts, dialog: BottomSheetDialog) {
        val context = content.context
        bindSubPage(content, R.id.site_info_data_row, R.string.browser_data_title, R.id.site_info_data_list,
            R.string.browser_data_delete) { host?.let { confirmDeleteAll(context, it, pageScripts, dialog) } }
        if (host == null) return

        val cookiesSummary = content.findViewById<TextView>(R.id.site_info_cookies_summary)
        val cookiesDelete = content.findViewById<View>(R.id.site_info_cookies_delete)
        val showCookies = {
            val count = BrowserStorageUtils.countCookies(host)
            cookiesSummary.text = context.getString(R.string.storage_cookies_count, count)
            showDeletable(cookiesDelete, count > 0)
        }
        showCookies()
        cookiesDelete.setOnClickListener {
            confirmDelete(context, R.string.browser_data_delete_cookies) {
                Timber.tag(TAG).d("cookies of $host deleted")
                BrowserStorageUtils.clearCookiesForHost(host, Runnable { showCookies() })
            }
        }

        val webStorageSummary = content.findViewById<TextView>(R.id.site_info_web_storage_summary)
        val webStorageDelete = content.findViewById<View>(R.id.site_info_web_storage_delete)
        val showWebStorage = {
            hasWebStorage(host, pageScripts) { saved ->
                webStorageSummary.setText(if (saved) R.string.browser_data_saved else R.string.storage_no_data)
                showDeletable(webStorageDelete, saved)
            }
        }
        showWebStorage()
        webStorageDelete.setOnClickListener {
            confirmDelete(context, R.string.browser_data_delete_web_storage) {
                Timber.tag(TAG).d("web storage of $host deleted")
                deleteWebStorage(host, pageScripts) { showWebStorage() }
            }
        }
    }

    private fun confirmDelete(context: Context, titleId: Int, onConfirmed: () -> Unit) {
        AlertDialog.Builder(context, R.style.DialogStyle)
            .setTitle(titleId)
            .setPositiveButton(R.string.storage_delete_confirm) { _, _ -> onConfirmed() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showDeletable(button: View, hasData: Boolean) {
        button.isEnabled = hasData
        button.alpha = if (hasData) 1f else DISABLED_ALPHA
    }

    private fun hasWebStorage(host: String, pageScripts: PageScripts, onResult: (Boolean) -> Unit) {
        originsOf(host) { origins ->
            if (origins.isNotEmpty()) return@originsOf onResult(true)
            pageScripts.evaluate(LOCAL_STORAGE_LENGTH) { length -> onResult((length.toIntOrNull() ?: 0) > 0) }
        }
    }

    private fun deleteWebStorage(host: String, pageScripts: PageScripts, onDone: () -> Unit) {
        originsOf(host) { origins ->
            origins.forEach { WebStorage.getInstance().deleteOrigin(it) }
            pageScripts.evaluate(CLEAR_LOCAL_STORAGE) { onDone() }
        }
    }

    private fun originsOf(host: String, onOrigins: (List<String>) -> Unit) {
        WebStorage.getInstance().getOrigins { all ->
            onOrigins(all.orEmpty().keys.map { it.toString() }.filter { HostName.of(it) == host })
        }
    }

    private fun confirmDeleteAll(context: Context, host: String, pageScripts: PageScripts, dialog: BottomSheetDialog) {
        AlertDialog.Builder(context, R.style.DialogStyle)
            .setTitle(R.string.storage_delete_title)
            .setMessage(context.getString(R.string.storage_delete_message, host))
            .setPositiveButton(R.string.storage_delete_confirm) { _, _ ->
                Timber.tag(TAG).d("all data of $host deleted")
                deleteWebStorage(host, pageScripts) {}
                BrowserStorageUtils.forgetHost(context, host)
                SettingsStorage.domainKey(host)?.let { SiteDataStore.forget(context, it) }
                BrowserStorageUtils.clearCookiesForHost(host, Runnable { dialog.dismiss() })
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun bindSubPage(
        content: View,
        rowId: Int,
        titleId: Int,
        listId: Int,
        actionId: Int? = null,
        onAction: () -> Unit = {}
    ) {
        val mainPage = content.findViewById<View>(R.id.site_info_main_page)
        val subPage = content.findViewById<View>(R.id.site_info_sub_page)
        val action = content.findViewById<TextView>(R.id.site_info_sub_page_action)
        val lists = listOf(R.id.site_info_permissions_list, R.id.site_info_data_list).map { content.findViewById<View>(it) }
        content.findViewById<View>(rowId).setOnClickListener {
            content.findViewById<TextView>(R.id.site_info_sub_page_title).setText(titleId)
            lists.forEach { it.visibility = if (it.id == listId) View.VISIBLE else View.GONE }
            if (actionId != null) {
                action.setText(actionId)
                action.setOnClickListener { onAction() }
            }
            action.visibility = if (actionId != null) View.VISIBLE else View.GONE
            subPage.layoutParams.height = mainPage.height
            slide(from = mainPage, to = subPage, forward = true)
        }
        content.findViewById<View>(R.id.site_info_sub_page_back).setOnClickListener {
            slide(from = subPage, to = mainPage, forward = false)
        }
    }

    private fun slide(from: View, to: View, forward: Boolean) {
        val width = from.width.toFloat()
        val direction = if (forward) 1 else -1
        to.translationX = direction * width
        to.visibility = View.VISIBLE
        to.animate().translationX(0f).setDuration(SLIDE_MILLIS).start()
        from.animate().translationX(-direction * width).setDuration(SLIDE_MILLIS)
            .withEndAction {
                from.visibility = View.INVISIBLE
                from.translationX = 0f
            }
            .start()
    }

    private const val TAG = "SiteInfoPopup"
    private const val SLIDE_MILLIS = 200L
    private const val DISABLED_ALPHA = 0.38f
    private const val LOCAL_STORAGE_LENGTH = "(function(){try{return localStorage.length}catch(e){return 0}})()"
    private const val CLEAR_LOCAL_STORAGE = "(function(){try{localStorage.clear();sessionStorage.clear()}catch(e){}})()"

    private fun labelOf(permission: SitePermission): Int = when (permission) {
        SitePermission.DENIED -> R.string.browser_permission_denied
        SitePermission.ASK -> R.string.browser_permission_ask
        SitePermission.ALLOWED -> R.string.browser_permission_allowed
    }

    private fun letterTile(host: String?): Drawable {
        val letter = if (!host.isNullOrEmpty()) host.substring(0, 1).uppercase() else "?"
        val palette = intArrayOf(
            0xFFE53935.toInt(), 0xFF8E24AA.toInt(), 0xFF3949AB.toInt(), 0xFF1E88E5.toInt(),
            0xFF00897B.toInt(), 0xFF43A047.toInt(), 0xFFF4511E.toInt(), 0xFF6D4C41.toInt(),
        )
        val color = palette[abs(host?.hashCode() ?: 0) % palette.size]

        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), background)

        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = Color.WHITE
            textSize = size * 0.55f
            textAlign = Paint.Align.CENTER
        }
        val metrics = text.fontMetrics
        val y = size / 2f - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(letter, size / 2f, y, text)

        return BitmapDrawable(null, bitmap)
    }

    private fun secureDetails(context: Context, secure: Boolean): String = context.getString(
        if (secure) R.string.browser_connection_secure_details else R.string.browser_connection_insecure_details
    )
}
