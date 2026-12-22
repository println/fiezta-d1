-keep class proto.media.hyflex.pagescripts.PageCallbacks {
    public *;
}
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
