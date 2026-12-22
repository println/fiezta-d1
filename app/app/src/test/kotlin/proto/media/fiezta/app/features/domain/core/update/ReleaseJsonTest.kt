package proto.media.fiezta.app.features.domain.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseJsonTest {

    private fun release(vararg urls: String) = """
        {"tag_name": "v1.4.0", "assets": [${urls.joinToString { "{\"browser_download_url\": \"$it\"}" }}]}
    """

    @Test
    fun `picks the apk published in the project releases`() {
        val json = release(
            "https://github.com/println/fiezta-d1/releases/download/v1.4.0/notes.txt",
            "https://github.com/println/fiezta-d1/releases/download/v1.4.0/fiezta-d1.apk"
        )

        assertEquals(
            LatestRelease("v1.4.0", "https://github.com/println/fiezta-d1/releases/download/v1.4.0/fiezta-d1.apk"),
            ReleaseJson.parse(json)
        )
    }

    @Test
    fun `an apk hosted elsewhere is ignored`() {
        assertNull(ReleaseJson.parse(release("https://example.invalid/fiezta-d1.apk")))
    }

    @Test
    fun `unreadable json gives no release`() {
        assertNull(ReleaseJson.parse("not json"))
    }
}
