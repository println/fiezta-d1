package proto.media.fiezta.browser.phone.settings.ui

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.util.AttributeSet
import android.view.View
import android.widget.ImageView
import proto.media.fiezta.browser.enhancements.VideoEnhancement
import proto.media.fiezta.browser.enhancements.VideoLook
import proto.media.fiezta.browser.phone.R
import proto.media.fiezta.browser.settings.BrowserSettings

class VideoLookPreference(context: Context, attrs: AttributeSet?) : ModeListPreference(context, attrs) {

    override val modes = listOf(
        mode(VideoLook.OFF, R.string.settings_video_look_off, R.string.settings_video_look_off_description),
        mode(VideoLook.VIVID, R.string.settings_video_look_vivid, R.string.settings_video_look_vivid_description),
        mode(VideoLook.CINEMA, R.string.settings_video_look_cinema, R.string.settings_video_look_cinema_description),
        mode(VideoLook.FILM, R.string.settings_video_look_film, R.string.settings_video_look_film_description),
        mode(VideoLook.RETRO, R.string.settings_video_look_retro, R.string.settings_video_look_retro_description),
        mode(VideoLook.BRIGHT, R.string.settings_video_look_bright, R.string.settings_video_look_bright_description)
    )

    override fun bindPreview(preview: ImageView, selected: String) {
        preview.visibility = View.VISIBLE
        preview.setImageResource(R.drawable.home_artwork)
        preview.contentDescription = context.getString(R.string.settings_video_look_preview)
        preview.colorFilter = previewFilter(VideoLook.parse(selected))
    }

    private fun previewFilter(look: VideoLook): ColorMatrixColorFilter? {
        val temperature = sharedPreferences.getInt(BrowserSettings.KEY_VIDEO_TEMPERATURE, 0)
        val values = VideoEnhancement.colorMatrix(look, temperature, dimmedForNight = false) ?: return null
        OFFSET_INDICES.forEach { values[it] *= 255f }
        return ColorMatrixColorFilter(ColorMatrix(values))
    }

    private fun mode(look: VideoLook, name: Int, description: Int) = Mode(look.value, name, description, look == VideoLook.DEFAULT)

    private companion object {
        val OFFSET_INDICES = listOf(4, 9, 14, 19)
    }
}
