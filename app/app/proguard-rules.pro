-dontwarn javax.annotation.**
-dontwarn org.codehaus.**

-keep class proto.media.fiezta.browser.bookmarks.Bookmark {
    public *;
}

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
