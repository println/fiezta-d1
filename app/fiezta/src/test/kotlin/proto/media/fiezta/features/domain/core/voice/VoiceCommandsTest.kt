package proto.media.fiezta.features.domain.core.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoiceCommandsTest {

    private val commands = VoiceCommands(
        listOf(
            VoiceCommandRule(VoiceCommand.EXIT_FULL_SCREEN, listOf("sai", "reduz", "diminui")),
            VoiceCommandRule(VoiceCommand.HOME, listOf("início", "home"), anywhere = true),
            VoiceCommandRule(VoiceCommand.FULL_SCREEN, listOf("tela cheia", "full screen"), anywhere = true),
            VoiceCommandRule(VoiceCommand.FULL_SCREEN, listOf("aumenta", "maximiza")),
            VoiceCommandRule(VoiceCommand.BACK, listOf("volta", "retorna", "back")),
            VoiceCommandRule(VoiceCommand.PLAY, listOf("toca", "continua", "play")),
            VoiceCommandRule(VoiceCommand.PAUSE, listOf("pausa", "para", "pause"))
        )
    )

    private fun command(vararg heard: String) = commands.command(heard.toList())

    @Test
    fun aSentenceThatStartsWithACommandVerbIsThatCommand() {
        assertEquals(VoiceCommand.PAUSE, command("pausa o vídeo aí"))
        assertEquals(VoiceCommand.BACK, command("volta pra página anterior"))
        assertEquals(VoiceCommand.PLAY, command("continua"))
        assertEquals(VoiceCommand.FULL_SCREEN, command("aumenta a tela"))
        assertEquals(VoiceCommand.EXIT_FULL_SCREEN, command("reduz a tela"))
    }

    @Test
    fun homeAndFullScreenCountAnywhereInTheSentence() {
        assertEquals(VoiceCommand.HOME, command("vai pro início"))
        assertEquals(VoiceCommand.HOME, command("volta pro início"))
        assertEquals(VoiceCommand.FULL_SCREEN, command("coloca em tela cheia"))
    }

    @Test
    fun leavingFullScreenWinsOverTheWordsFullScreen() {
        assertEquals(VoiceCommand.EXIT_FULL_SCREEN, command("sai da tela cheia"))
    }

    @Test
    fun namesOfSongsAndBandsAreNotCommands() {
        assertNull(command("o rappa"))
        assertNull(command("One Step Closer Linkin Park"))
        assertNull(command("o surto"))
        assertNull(command("Raimundos Mulher de Fases"))
    }

    @Test
    fun aVerbInsideAWordDoesNotCount() {
        assertNull(command("paraquedas"))
        assertNull(command("voltaire"))
    }

    @Test
    fun caseAccentsAndPunctuationAreIgnored() {
        assertEquals(VoiceCommand.HOME, command("  Inicio. "))
        assertEquals(VoiceCommand.PAUSE, command("PAUSA!"))
    }

    @Test
    fun anyOfTheRecognizerCandidatesCanCarryTheCommand() {
        assertEquals(VoiceCommand.FULL_SCREEN, command("os screen", "Full Screen"))
    }

    @Test
    fun aSingleCommandWordToleratesASmallSlip() {
        assertEquals(VoiceCommand.FULL_SCREEN, command("tela cheio"))
    }

    @Test
    fun thePhrasesAreOfferedToTheRecognizerAsHints() {
        assertEquals(
            listOf(
                "sai", "reduz", "diminui", "início", "home", "tela cheia", "full screen", "aumenta", "maximiza",
                "volta", "retorna", "back", "toca", "continua", "play", "pausa", "para", "pause"
            ),
            commands.phrases
        )
    }
}
