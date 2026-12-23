package io.github.maershal.spanigation.domain.settings

import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.VerbOrder
import kotlinx.coroutines.flow.Flow

/** [answerMethod] and [practiceSet] are for new rounds; an open round keeps its own. */
data class Settings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val answerMethod: AnswerMethod = AnswerMethod.IN_MIND,
    val practiceSet: FormFilter = FormFilter(),
    val verbOrder: VerbOrder = VerbOrder.ALPHABET,
)

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

enum class AnswerMethod { IN_MIND, TYPED }

interface SettingsRepository {
    val settings: Flow<Settings>

    suspend fun setTheme(theme: ThemeChoice)

    suspend fun setAnswerMethod(method: AnswerMethod)

    suspend fun setPracticeSet(set: FormFilter)

    suspend fun setVerbOrder(order: VerbOrder)
}
