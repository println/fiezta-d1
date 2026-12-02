-dontwarn javax.annotation.**
-dontwarn org.codehaus.**

-keep class proto.media.fiezta.features.domain.core.bookmarks.Bookmark {
    public *;
}

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
