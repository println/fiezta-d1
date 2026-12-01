package proto.media.fiezta.features.domain.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceCommandsTest {

    private val commands = VoiceCommands(
        mapOf(
            VoiceCommand.HOME to listOf("início", "home"),
            VoiceCommand.RELOAD to listOf("recarregar", "reload"),
            VoiceCommand.FULL_SCREEN to listOf("tela cheia", "full screen")
        )
    )

    private fun match(vararg heard: String) = commands.match(heard.toList())

    @Test
    fun eachPhraseMatchesItsCommand() {
        assertEquals(VoiceCommand.HOME, match("início"))
        assertEquals(VoiceCommand.HOME, match("home"))
        assertEquals(VoiceCommand.RELOAD, match("recarregar"))
        assertEquals(VoiceCommand.FULL_SCREEN, match("full screen"))
    }

    @Test
    fun caseAccentsPunctuationAndExtraSpacesAreIgnored() {
        assertEquals(VoiceCommand.HOME, match("  Inicio. "))
        assertEquals(VoiceCommand.FULL_SCREEN, match("Tela   cheia!"))
        assertEquals(VoiceCommand.RELOAD, match("RECARREGAR"))
    }

    @Test
    fun anyOfTheRecognizerCandidatesCanCarryTheCommand() {
        assertEquals(VoiceCommand.FULL_SCREEN, match("os screen", "Full Screen", "fuscreen"))
        assertEquals(VoiceCommand.HOME, match("homem", "home"))
    }

    @Test
    fun anExactCandidateWinsOverAnEarlierNearMiss() {
        assertEquals(VoiceCommand.HOME, match("tela cheio", "home"))
    }

    @Test
    fun longerPhrasesTolerateSmallRecognitionSlips() {
        assertEquals(VoiceCommand.FULL_SCREEN, match("tela cheio"))
        assertEquals(VoiceCommand.RELOAD, match("recarrega"))
        assertEquals(VoiceCommand.HOME, match("inicia"))
    }

    @Test
    fun shortPhrasesMustBeExact() {
        assertNull(match("homem"))
        assertNull(match("hope"))
    }

    @Test
    fun aPhraseThatOnlyContainsACommandIsASearch() {
        assertNull(match("tela cheia do vídeo"))
        assertNull(match("início da música"))
        assertNull(match("recarregar celular"))
        assertNull(match("Legião Urbana"))
        assertNull(match(""))
        assertNull(commands.match(emptyList()))
    }

    @Test
    fun phrasesAreListedOnceForBiasingTheRecognizer() {
        assertEquals(listOf("início", "home", "recarregar", "reload", "tela cheia", "full screen"), commands.phrases)
    }
}
