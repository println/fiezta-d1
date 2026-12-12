package proto.media.fiezta.browser.bookmarks

import android.content.Context
import proto.media.fiezta.browser.settings.BrowserSettings
import proto.media.hyflex.HyflexBrowser
import io.realm.Realm
import io.realm.RealmResults
import timber.log.Timber

object BookmarkUtils {
    private const val TAG = "BookmarkUtils"
    private const val BOOKMARK_VIEW_SIZE_IN_DP = 180f

    @JvmStatic
    fun addBookmark(browser: HyflexBrowser, onSaved: () -> Unit = {}) {
        val pageTitle = browser.navigation.title
        val pageUrl = browser.navigation.url
        browser.page.capture(BOOKMARK_VIEW_SIZE_IN_DP) { thumbnail ->
            val bookmark = Bookmark()
            bookmark.title = pageTitle
            bookmark.url = pageUrl
            bookmark.thumbnail = thumbnail
            bookmark.createdAt = System.currentTimeMillis()
            val realm = Realm.getDefaultInstance()
            try {
                realm.executeTransaction { realm1 ->
                    val max = realm1.where(Bookmark::class.java).max("sortOrder")
                    bookmark.sortOrder = if (max == null) 0 else max.toInt() + 1
                    realm1.insert(bookmark)
                }
            } finally {
                realm.close()
            }
            Timber.tag(TAG).d("bookmark added")
            onSaved()
        }
    }

    @JvmStatic
    fun seedDefaultFavoritesOnce(context: Context, realm: Realm) {
        if (BrowserSettings.areDefaultFavoritesSeeded(context)) {
            return
        }
        if (realm.where(Bookmark::class.java).count() == 0L) {
            realm.executeTransaction { realm1 ->
                addDefaultFavorite(realm1, "Google", "https://www.google.com", 0)
                addDefaultFavorite(realm1, "YouTube", "https://www.youtube.com", 1)
            }
        }
        BrowserSettings.markDefaultFavoritesSeeded(context)
    }

    private fun addDefaultFavorite(realm: Realm, title: String, url: String, sortOrder: Int) {
        val bookmark = Bookmark()
        bookmark.title = title
        bookmark.url = url
        bookmark.sortOrder = sortOrder
        bookmark.createdAt = System.currentTimeMillis()
        realm.insert(bookmark)
    }

    @JvmStatic
    fun getBookmarks(realm: Realm): RealmResults<Bookmark> {
        return realm.where(Bookmark::class.java).sort("sortOrder").findAll()
    }

    @JvmStatic
    fun findByUrl(realm: Realm, url: String?): Bookmark? {
        if (url.isNullOrEmpty()) {
            return null
        }
        return realm.where(Bookmark::class.java).findAll().firstOrNull { BookmarkUrlMatch.sameUrl(it.url, url) }
    }

    @JvmStatic
    fun statusOf(url: String?): BookmarkStatus {
        val realm = Realm.getDefaultInstance()
        return try {
            val bookmark = findByUrl(realm, url)
            when {
                bookmark == null -> BookmarkStatus.NONE
                bookmark.isPreventDelete -> BookmarkStatus.LOCKED
                else -> BookmarkStatus.SAVED
            }
        } finally {
            realm.close()
        }
    }

    @JvmStatic
    fun titlesAndUrls(): List<Pair<String?, String?>> {
        val realm = Realm.getDefaultInstance()
        return try {
            getBookmarks(realm).map { it.title to it.url }
        } finally {
            realm.close()
        }
    }

    @JvmStatic
    fun removeByUrl(url: String?) {
        val realm = Realm.getDefaultInstance()
        try {
            realm.executeTransaction { transactionRealm ->
                val bookmark = findByUrl(transactionRealm, url)
                Timber.tag(TAG).d("bookmark removed=${bookmark != null}")
                bookmark?.deleteFromRealm()
            }
        } finally {
            realm.close()
        }
    }
}
