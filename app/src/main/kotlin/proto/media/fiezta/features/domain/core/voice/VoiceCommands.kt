package proto.media.fiezta.features.domain.core.voice

import java.text.Normalizer
import java.util.Locale

enum class VoiceCommand { HOME, RELOAD, FULL_SCREEN }

class VoiceCommands(phrasesByCommand: Map<VoiceCommand, List<String>>) {

    val phrases: List<String> = phrasesByCommand.values.flatten().distinct()

    private val commandByPhrase: Map<String, VoiceCommand> =
        phrasesByCommand.flatMap { (command, list) -> list.map { normalize(it) to command } }.toMap()

    fun match(candidates: List<String>): VoiceCommand? {
        val heard = candidates.map(::normalize)
        return heard.firstNotNullOfOrNull { commandByPhrase[it] }
            ?: heard.firstNotNullOfOrNull(::closeEnough)
    }

    private fun closeEnough(heard: String): VoiceCommand? =
        commandByPhrase.entries.firstOrNull { (phrase, _) -> editDistance(heard, phrase) <= toleranceFor(phrase) }?.value

    private fun toleranceFor(phrase: String): Int = when {
        phrase.length < SHORT_PHRASE -> 0
        phrase.length < LONG_PHRASE -> 1
        else -> 2
    }

    private fun editDistance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val substitution = previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
            }
            previous = current
        }
        return previous[b.length]
    }

    private fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(DIACRITICS, "")
            .replace(PUNCTUATION, " ")
            .trim()
            .replace(SPACES, " ")

    private companion object {
        const val SHORT_PHRASE = 5
        const val LONG_PHRASE = 10
        val DIACRITICS = Regex("""\p{M}+""")
        val PUNCTUATION = Regex("""[\p{P}\p{S}]+""")
        val SPACES = Regex("""\s+""")
    }
}
