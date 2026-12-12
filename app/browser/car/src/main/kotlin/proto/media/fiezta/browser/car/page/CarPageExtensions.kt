package proto.media.fiezta.browser.car.page

import android.content.Context
import proto.media.fiezta.browser.FieztaBrowser
import proto.media.fiezta.browser.api.PageExtensions

object CarPageExtensions {

    fun create(context: Context, browser: FieztaBrowser) = PageExtensions(
        zoom = CarPageZoom(context, browser),
        aspectRatio = CarPageAspectRatio(context, browser)
    )
}
