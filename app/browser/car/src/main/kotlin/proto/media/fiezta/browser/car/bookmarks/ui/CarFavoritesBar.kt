package proto.media.fiezta.browser.car.bookmarks.ui

import android.content.SharedPreferences
import android.support.v7.widget.LinearLayoutManager
import android.support.v7.widget.RecyclerView
import io.realm.OrderedRealmCollectionChangeListener
import io.realm.Realm
import io.realm.RealmResults
import proto.media.fiezta.browser.bookmarks.Bookmark
import proto.media.fiezta.browser.bookmarks.BookmarkUtils
import proto.media.fiezta.browser.bookmarks.SiteColorStore

class CarFavoritesBar(
    private val view: RecyclerView,
    isActive: () -> Boolean,
    onSelected: (String) -> Unit
) {

    private val adapter = CarFavoritesBarAdapter(emptyList())
    private val realm: Realm = Realm.getDefaultInstance()
    private val bookmarks: RealmResults<Bookmark>
    private val siteColorListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        adapter.notifyDataSetChanged()
    }

    init {
        val context = view.context
        view.layoutManager = LinearLayoutManager(context)
        adapter.setOnBookmarkSelected { bookmark -> bookmark.url?.let(onSelected) }
        view.adapter = adapter
        SiteColorStore.registerChangeListener(context, siteColorListener)
        BookmarkUtils.seedDefaultFavoritesOnce(context, realm)
        bookmarks = BookmarkUtils.getBookmarks(realm)
        show(bookmarks)
        bookmarks.addChangeListener(OrderedRealmCollectionChangeListener<RealmResults<Bookmark>> { results, _ ->
            if (isActive()) show(results)
        })
    }

    fun release() {
        SiteColorStore.unregisterChangeListener(view.context, siteColorListener)
        bookmarks.removeAllChangeListeners()
        realm.close()
    }

    private fun show(results: RealmResults<Bookmark>) {
        adapter.setBookmarks(results.toMutableList())
        adapter.notifyDataSetChanged()
    }
}
