package proto.media.fiezta.features.domain.core.voice

import java.text.Normalizer
import java.util.Locale

enum class VoiceCommand { BACK, HOME, PLAY, PAUSE, PLAY_PAUSE, FULL_SCREEN, EXIT_FULL_SCREEN }

class VoiceCommandRule(val command: VoiceCommand, val phrases: List<String>, val anywhere: Boolean = false)

class VoiceCommands(private val rules: List<VoiceCommandRule>) {

    val phrases: List<String> = rules.flatMap { it.phrases }.distinct()

    private val commandByPhrase: Map<String, VoiceCommand> =
        rules.flatMap { rule -> rule.phrases.map { normalize(it) to rule.command } }.toMap()

    fun match(candidates: List<String>): VoiceCommand? {
        val heard = candidates.map(::normalize)
        return heard.firstNotNullOfOrNull { commandByPhrase[it] }
            ?: heard.firstNotNullOfOrNull(::closeEnough)
    }

    fun command(candidates: List<String>): VoiceCommand? =
        match(candidates) ?: candidates.map { " ${normalize(it)} " }.firstNotNullOfOrNull(::ruleFor)

    private fun ruleFor(heard: String): VoiceCommand? = rules.firstOrNull { rule ->
        rule.phrases.map(::normalize).any { phrase ->
            if (rule.anywhere) heard.contains(" $phrase ") else heard.startsWith(" $phrase ")
        }
    }?.command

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
