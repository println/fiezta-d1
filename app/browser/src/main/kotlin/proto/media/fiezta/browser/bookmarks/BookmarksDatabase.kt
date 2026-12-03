package proto.media.fiezta.browser.bookmarks

import android.content.Context
import io.realm.Realm
import io.realm.RealmConfiguration

object BookmarksDatabase {
    private const val SCHEMA_VERSION = 2L

    fun configure(context: Context) {
        Realm.init(context)
        Realm.setDefaultConfiguration(
            RealmConfiguration.Builder()
                .name("db.realm")
                .modules(BookmarksRealmModule())
                .schemaVersion(SCHEMA_VERSION)
                .deleteRealmIfMigrationNeeded()
                .allowWritesOnUiThread(true)
                .build()
        )
    }

    fun isFavorite(url: String?): Boolean {
        val realm = Realm.getDefaultInstance()
        return try {
            BookmarkUtils.findByUrl(realm, url) != null
        } finally {
            realm.close()
        }
    }
}
