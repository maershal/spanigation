package io.github.maershal.spanigation.domain.learning

import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.content.answerKey
import java.text.Normalizer

/**
 * Compares what the phone has heard with the answers. Only a hit is certain: anything else may be a mistake of the
 * phone, so it is never a mistake of the user.
 */
object SpokenAnswer {
    /**
     * [heard] goes from the most to the least likely. The first text that is a form of the verb decides, so *habló*
     * further down does not save an answer that sounded like *hablo*.
     */
    fun isHit(heard: List<String>, accepted: List<String>, otherForms: List<VerbForm>): Boolean {
        val right = accepted.mapTo(mutableSetOf(), ::soundKey)
        val others = otherForms.flatMapTo(mutableSetOf()) { form -> form.answers.map(::soundKey) }
        for (text in heard) {
            val readings = readings(text)
            if (readings.any { it in right }) return true
            if (readings.any { it in others }) return false
        }
        return false
    }

    /** The whole text, and the text without words that people say around a form: *que*, *yo*, *(habla) tú*. */
    private fun readings(text: String): List<String> {
        val words = words(text)
        val withoutQue = if (words.firstOrNull() == "que") words.drop(1) else words
        val bare = when {
            withoutQue.firstOrNull() in PRONOUNS -> withoutQue.drop(1)
            withoutQue.lastOrNull() in PRONOUNS -> withoutQue.dropLast(1)
            else -> withoutQue
        }
        return listOf(words, withoutQue, bare).filter { it.isNotEmpty() }.distinct().map(::soundKey)
    }

    private fun soundKey(text: String): String = soundKey(words(text))

    private fun soundKey(words: List<String>): String = words.joinToString(" ", transform = ::sound)

    private fun words(text: String): List<String> =
        answerKey(text).map { if (it.isLetter()) it else ' ' }.joinToString("").split(' ').filter { it.isNotEmpty() }

    /** The same for words that sound the same in Spain. *Z* and *s* differ there, and so does the stressed vowel. */
    private fun sound(word: String): String {
        val result = StringBuilder(word.length)
        var index = 0
        while (index < word.length) {
            val char = word[index]
            val next = word.getOrNull(index + 1)
            val isBeforeFront = next != null && next in FRONT_VOWELS
            when {
                char == 'c' && next == 'h' -> { result.append("ch"); index++ }
                char == 'l' && next == 'l' -> { result.append('y'); index++ }
                char == 'q' && next == 'u' -> { result.append('k'); index++ }
                char == 'g' && next == 'u' && word.getOrNull(index + 2).let { it != null && it in FRONT_VOWELS } -> {
                    result.append('g')
                    index++
                }
                char == 'g' && isBeforeFront -> result.append('j')
                char == 'c' -> result.append(if (isBeforeFront) 'z' else 'k')
                char == 'v' -> result.append('b')
                char == 'ü' -> result.append('u')
                char == 'h' -> Unit
                else -> result.append(char)
            }
            index++
        }
        return result.toString().let { if (hasOneSyllable(it)) withoutAcute(it) else it }
    }

    /** The accent of *sé* or *dé* only tells it from another word in writing. */
    private fun hasOneSyllable(sound: String): Boolean {
        val vowels = Regex("[aeiouáéíóú]+").findAll(sound).map { it.value }.toList()
        val only = vowels.singleOrNull() ?: return false
        val isHiatus = only.length > 1 && only.any { it in "íú" }
        return !isHiatus && only.count { it in "aeoáéó" } <= 1
    }

    private fun withoutAcute(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFD).filter { it != '\u0301' }.let { Normalizer.normalize(it, Normalizer.Form.NFC) }

    private const val FRONT_VOWELS = "eiéí"

    /** *El* and *tu* as well, because the phone cannot know which one was meant. */
    private val PRONOUNS = setOf(
        "yo", "tú", "tu", "él", "el", "ella", "usted", "nosotros", "nosotras", "vosotros", "vosotras", "ellos", "ellas", "ustedes",
    )
}
