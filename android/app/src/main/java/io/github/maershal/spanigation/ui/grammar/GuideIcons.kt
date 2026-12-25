package io.github.maershal.spanigation.ui.grammar

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.maershal.spanigation.R
import io.github.maershal.spanigation.domain.grammar.GuideIcon
import io.github.maershal.spanigation.domain.grammar.GuideTopic
import io.github.maershal.spanigation.ui.theme.Palette

/** How much of the colour of the topic is mixed into the card. */
private const val TINT = 0.12f

@get:DrawableRes
internal val GuideIcon.drawable: Int
    get() = when (this) {
        GuideIcon.BALANCE -> R.drawable.ic_guide_balance
        GuideIcon.TIMELINE -> R.drawable.ic_guide_timeline
        GuideIcon.MOOD -> R.drawable.ic_guide_mood
        GuideIcon.COMMAND -> R.drawable.ic_guide_command
        GuideIcon.ARROW -> R.drawable.ic_guide_arrow
        GuideIcon.TAG -> R.drawable.ic_guide_tag
        GuideIcon.PERSON -> R.drawable.ic_guide_person
        GuideIcon.SCALE -> R.drawable.ic_guide_scale
        GuideIcon.QUESTION -> R.drawable.ic_guide_question
        GuideIcon.SOUND -> R.drawable.ic_volume
        GuideIcon.QUOTE -> R.drawable.ic_guide_quote
        GuideIcon.BOOK -> R.drawable.ic_book
    }

@get:StringRes
internal val GuideTopic.label: Int
    get() = when (this) {
        GuideTopic.VERBS -> R.string.guide_topic_verbs
        GuideTopic.NOUNS -> R.string.guide_topic_nouns
        GuideTopic.PRONOUNS -> R.string.guide_topic_pronouns
        GuideTopic.ADJECTIVES -> R.string.guide_topic_adjectives
        GuideTopic.PREPOSITIONS -> R.string.guide_topic_prepositions
        GuideTopic.SENTENCE -> R.string.guide_topic_sentence
    }

/** The field at the top of a tile and the sign on it. Never the accent colour, which is too light for a light card. */
internal fun topicColors(topic: GuideTopic, palette: Palette): Pair<Color, Color> {
    val role = when (topic) {
        GuideTopic.VERBS, GuideTopic.SENTENCE -> palette.primary
        GuideTopic.NOUNS, GuideTopic.ADJECTIVES -> palette.success
        GuideTopic.PRONOUNS, GuideTopic.PREPOSITIONS -> palette.help
    }
    return lerp(palette.card, role, TINT) to role
}
