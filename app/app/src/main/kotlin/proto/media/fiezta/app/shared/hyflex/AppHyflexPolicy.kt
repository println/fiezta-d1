package proto.media.fiezta.app.shared.hyflex

import android.content.Context
import proto.media.fiezta.BuildConfig
import proto.media.fiezta.browser.FieztaBrowserPolicy

open class AppHyflexPolicy(context: Context) : FieztaBrowserPolicy(context) {

    override fun isDebuggable(): Boolean = BuildConfig.DEBUG
}
