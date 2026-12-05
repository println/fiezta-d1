package proto.media.fiezta.browser.phone.menu.ui

import proto.media.fiezta.browser.phone.settings.ui.BrowserSettingsActivity
import android.content.Context
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.widget.ImageViewCompat
import proto.media.fiezta.browser.settings.site.SettingsStorage
import proto.media.fiezta.browser.bookmarks.BookmarkUtils
import proto.media.fiezta.browser.bookmarks.BookmarksDatabase
import proto.media.hyflex.HyflexBrowser
import proto.media.hyflex.navigation.HostName
import proto.media.fiezta.browser.phone.R
import proto.media.fiezta.browser.phone.menu.PhoneBrowserMenu

object BrowserMenuPopup {

    @JvmStatic
    fun show(context: Context, anchor: View, browser: HyflexBrowser, hasPage: Boolean, menu: PhoneBrowserMenu?, showBookmarks: () -> Unit, showHistory: () -> Unit) {
        val content = LayoutInflater.from(context).inflate(R.layout.popup_browser_menu, null)

        val navRow = content.findViewById<View>(R.id.menu_nav_row)
        val addBookmark = content.findViewById<View>(R.id.menu_add_bookmark)
        val openIn = content.findViewById<View>(R.id.menu_open_in)
        val desktopSite = content.findViewById<View>(R.id.menu_desktop_site)
        val navVisibility = if (hasPage) View.VISIBLE else View.GONE
        navRow.visibility = navVisibility
        addBookmark.visibility = navVisibility
        openIn.visibility = navVisibility
        desktopSite.visibility = navVisibility

        val menuWidth = (250 * context.resources.displayMetrics.density).toInt()
        val popupWindow = PopupWindow(content, menuWidth, ViewGroup.LayoutParams.WRAP_CONTENT, true)
        popupWindow.setBackgroundDrawable(ColorDrawable(0))
        popupWindow.isOutsideTouchable = true
        popupWindow.elevation = 8 * context.resources.displayMetrics.density

        if (hasPage) {
            val back = content.findViewById<View>(R.id.menu_back)
            val forward = content.findViewById<View>(R.id.menu_forward)
            back.isEnabled = browser.navigation.canGoBack()
            back.alpha = if (browser.navigation.canGoBack()) 1f else 0.4f
            forward.isEnabled = browser.navigation.canGoForward()
            forward.alpha = if (browser.navigation.canGoForward()) 1f else 0.4f

            back.setOnClickListener {
                browser.navigation.goBack()
                popupWindow.dismiss()
            }
            forward.setOnClickListener {
                browser.navigation.goForward()
                popupWindow.dismiss()
            }
            content.findViewById<View>(R.id.menu_refresh).setOnClickListener {
                browser.navigation.reload()
                popupWindow.dismiss()
            }
            content.findViewById<View>(R.id.menu_share).setOnClickListener {
                popupWindow.dismiss()
                val shareIntent = Intent(Intent.ACTION_SEND)
                shareIntent.type = "text/plain"
                shareIntent.putExtra(Intent.EXTRA_TEXT, browser.navigation.url)
                context.startActivity(Intent.createChooser(shareIntent, null))
            }
            val isFavorite = BookmarksDatabase.isFavorite(browser.navigation.url)
            showFavoriteState(content.findViewById(R.id.menu_add_bookmark_icon), isFavorite)
            addBookmark.setOnClickListener {
                popupWindow.dismiss()
                if (isFavorite) BookmarkUtils.removeByUrl(browser.navigation.url) else BookmarkUtils.addBookmark(browser)
            }
            openIn.setOnClickListener {
                popupWindow.dismiss()
                val viewIntent = Intent(Intent.ACTION_VIEW)
                viewIntent.data = Uri.parse(browser.navigation.url)
                context.startActivity(Intent.createChooser(viewIntent, null))
            }

            val url = browser.navigation.url
            val host = HostName.of(url)
            val desktopSwitch = content.findViewById<SwitchCompat>(R.id.menu_desktop_site_switch)
            desktopSwitch.isChecked = SettingsStorage.isDesktopEnabledForHost(context, host)
            desktopSwitch.setOnCheckedChangeListener { _, isChecked ->
                SettingsStorage.setDesktopOverride(context, host, isChecked)
                browser.navigation.reload()
            }
        }

        content.findViewById<View>(R.id.menu_bookmarks).setOnClickListener {
            popupWindow.dismiss()
            showBookmarks()
        }
        content.findViewById<View>(R.id.menu_history).setOnClickListener {
            popupWindow.dismiss()
            showHistory()
        }
        bindHostItem(content, R.id.menu_warnings, popupWindow, menu) { it.showWarnings() }
        content.findViewById<View>(R.id.menu_settings).setOnClickListener {
            popupWindow.dismiss()
            menu?.showSettings() ?: context.startActivity(Intent(context, BrowserSettingsActivity::class.java))
        }

        popupWindow.showAsDropDown(anchor, 0, -anchor.height)
    }

    private fun bindHostItem(content: View, id: Int, popupWindow: PopupWindow, menu: PhoneBrowserMenu?, action: (PhoneBrowserMenu) -> Unit) {
        val item = content.findViewById<View>(id)
        if (menu == null) {
            item.visibility = View.GONE
            return
        }
        item.setOnClickListener {
            popupWindow.dismiss()
            action(menu)
        }
    }

    private fun showFavoriteState(icon: AppCompatImageView, isFavorite: Boolean) {
        if (isFavorite) {
            icon.setImageResource(R.drawable.ic_car_favorite_filled)
            ImageViewCompat.setImageTintList(icon, null)
        }
    }
}
