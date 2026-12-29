package io.github.maershal.spanigation.domain.settings

import io.github.maershal.spanigation.domain.learning.SessionPlanner
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.reminder.Reminder
import kotlinx.coroutines.flow.Flow

/** [answerMethod], [practiceSet] and [roundSize] are for new rounds; an open round keeps its own. */
data class Settings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val answerMethod: AnswerMethod = AnswerMethod.IN_MIND,
    val practiceSet: FormFilter = FormFilter(),
    val verbOrder: VerbOrder = VerbOrder.ALPHABET,
    /** The Polish meaning stays hidden on a card until it is asked for or the solution is shown. */
    val hideTranslation: Boolean = false,
    val accentPolicy: AccentPolicy = AccentPolicy.STRICT,
    /** One of [SPEECH_RATES]; 1 is the ordinary speed of the voice. */
    val speechRate: Float = 1f,
    /** Reads the solution aloud once, as soon as it is shown. */
    val autoPlayTts: Boolean = false,
    /** One of [ROUND_SIZES]. */
    val roundSize: Int = SessionPlanner.MAX_QUESTIONS,
    /** The most forms started in one day by an ordinary round, one of [NEW_PER_DAY]. Null means no limit. */
    val newPerDay: Int? = 10,
    val verbLayout: VerbLayout = VerbLayout.LIST,
    /** Graded answers a day, one of [DAILY_GOALS]. */
    val dailyGoal: Int = 20,
    val reminder: Reminder = Reminder(),
    /** Movement, vibration and the picture that go with answers. They never carry information of their own. */
    val effects: Boolean = true,
) {
    companion object {
        val SPEECH_RATES = listOf(0.75f, 1f, 1.25f)
        val ROUND_SIZES = listOf(5, 10, 15, 20, 30)
        val NEW_PER_DAY = listOf(5, 10, 20, 30, null)
        val DAILY_GOALS = listOf(10, 20, 30, 50, 100)
    }
}

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** How the library shows its verbs: one below another, or in columns. */
enum class VerbLayout { LIST, GRID }

/** The names are stored with rounds, grades and settings, so they must never change. */
enum class AnswerMethod {
    IN_MIND,
    TYPED,

    /** One of a few options, see `DistractorPicker`. */
    MULTIPLE_CHOICE,

    /** The infinitive is heard instead of read, then as [IN_MIND]. Needs a voice. */
    AUDIO_ONLY,

    /** Said aloud and recognised by the phone. What it does not recognise is judged by the user, as [IN_MIND]. */
    SPOKEN;

    /** The solution can be revealed before there is any grade, and then the user judges the answer. */
    val isSelfAssessed: Boolean get() = this == IN_MIND || this == AUDIO_ONLY || this == SPOKEN
}

/**
 * What happens to a typed answer that lacks nothing but an accent. Another form of the verb, e.g. *hablo* for *habló*,
 * and *n* for *ñ* are never such answers.
 */
enum class AccentPolicy {
    /** A mistake, as every other one. */
    STRICT,

    /** The first one at a question is not graded, so that it can be corrected. The second is a mistake. */
    RETRY_ONCE,

    /** Right, with a reminder of the spelling. */
    LENIENT,
}

interface SettingsRepository {
    val settings: Flow<Settings>

    suspend fun setTheme(theme: ThemeChoice)

    suspend fun setAnswerMethod(method: AnswerMethod)

    suspend fun setPracticeSet(set: FormFilter)

    suspend fun setVerbOrder(order: VerbOrder)

    suspend fun setVerbLayout(layout: VerbLayout)

    suspend fun setHideTranslation(isHidden: Boolean)

    suspend fun setAccentPolicy(policy: AccentPolicy)

    /** [rate] is one of [Settings.SPEECH_RATES]. */
    suspend fun setSpeechRate(rate: Float)

    suspend fun setAutoPlayTts(isOn: Boolean)

    /** [size] is one of [Settings.ROUND_SIZES]. */
    suspend fun setRoundSize(size: Int)

    /** [limit] is one of [Settings.NEW_PER_DAY]. */
    suspend fun setNewPerDay(limit: Int?)

    /** [goal] is one of [Settings.DAILY_GOALS]. */
    suspend fun setDailyGoal(goal: Int)

    suspend fun setReminder(reminder: Reminder)

    suspend fun setEffects(isOn: Boolean)
}
