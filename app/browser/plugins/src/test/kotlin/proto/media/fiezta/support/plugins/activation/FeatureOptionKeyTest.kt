package proto.media.fiezta.support.plugins.activation

import org.junit.Assert.assertEquals
import org.junit.Test

class FeatureOptionKeyTest {

    @Test
    fun keyNamesPluginPageAndFeature() {
        assertEquals("pref_plugin_youtube_video_media_controls", FeatureOptionKey.of("youtube", "video", "media-controls"))
    }

    @Test
    fun theSameFeatureOnAnotherPageHasItsOwnKey() {
        assertEquals("pref_plugin_youtube_shorts_media_controls", FeatureOptionKey.of("youtube", "shorts", "media-controls"))
    }
}
