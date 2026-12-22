package proto.media.fiezta.browser.bookmarks

interface BookmarksClickCallback {
    fun onBookmarkSelected(bookmark: Bookmark)
    fun onBookmarkFragmentClose()
}
