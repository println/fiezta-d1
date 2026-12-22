package proto.media.fiezta.browser.plugins

import org.junit.Assert.assertEquals
import org.junit.Test
import proto.media.fiezta.support.plugins.model.PageStage
import proto.media.fiezta.support.plugins.model.PageVisibility
import proto.media.hyflex.pagescripts.DocumentStage
import proto.media.hyflex.api.Presence

class PluginLifecycleAlignmentTest {

    @Test
    fun everyDocumentStageMapsToThePageStageWithTheSameJsName() {
        for (stage in DocumentStage.values()) {
            assertEquals(stage.jsName, stage.toPageStage().jsName)
        }
    }

    @Test
    fun everyPageStageIsReachableFromADocumentStage() {
        assertEquals(PageStage.values().toSet(), DocumentStage.values().map { it.toPageStage() }.toSet())
    }

    @Test
    fun onlyTheBackgroundPresenceHidesThePage() {
        assertEquals(PageVisibility.BACKGROUND, Presence.BACKGROUND.toPageVisibility())
        assertEquals(PageVisibility.FOREGROUND, Presence.ON_SCREEN.toPageVisibility())
        assertEquals(PageVisibility.FOREGROUND, Presence.FOREGROUND.toPageVisibility())
    }
}
