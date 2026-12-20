package io.github.maershal.spanigation.domain.settings

import kotlinx.coroutines.flow.Flow

/** [answerMethod] is the default for new rounds; an open round keeps its own method. */
data class Settings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val answerMethod: AnswerMethod = AnswerMethod.IN_MIND,
)

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

enum class AnswerMethod { IN_MIND, TYPED }

interface SettingsRepository {
    val settings: Flow<Settings>

    suspend fun setTheme(theme: ThemeChoice)

    suspend fun setAnswerMethod(method: AnswerMethod)
}
