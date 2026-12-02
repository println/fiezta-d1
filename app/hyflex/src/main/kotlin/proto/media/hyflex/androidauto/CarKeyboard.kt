package proto.media.hyflex.androidauto

import android.webkit.WebView
import proto.media.hyflex.callPage

internal fun WebView.showCarKeyboardIfInput() = callPage("showKeyboardIfInput")
