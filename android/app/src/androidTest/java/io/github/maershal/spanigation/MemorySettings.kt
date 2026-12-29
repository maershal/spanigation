package io.github.maershal.spanigation

import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.Settings
import io.github.maershal.spanigation.domain.settings.SettingsRepository
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.domain.settings.VerbLayout
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Settings without a file, and without the limit of new forms, so that tests may play one round after another. With [failWrites] every change is refused, as on a full disk. */
class MemorySettings : SettingsRepository {
    override val settings = MutableStateFlow(Settings(newPerDay = null))
    var failWrites = false

    private fun change(new: (Settings) -> Settings) {
        if (failWrites) throw IOException("test")
        settings.update(new)
    }

    override suspend fun setTheme(theme: ThemeChoice) = change { it.copy(theme = theme) }
    override suspend fun setAnswerMethod(method: AnswerMethod) = change { it.copy(answerMethod = method) }
    override suspend fun setPracticeSet(set: FormFilter) = change { it.copy(practiceSet = set) }
    override suspend fun setVerbOrder(order: VerbOrder) = change { it.copy(verbOrder = order) }
    override suspend fun setVerbLayout(layout: VerbLayout) = change { it.copy(verbLayout = layout) }
    override suspend fun setHideTranslation(isHidden: Boolean) = change { it.copy(hideTranslation = isHidden) }
    override suspend fun setAccentPolicy(policy: AccentPolicy) = change { it.copy(accentPolicy = policy) }
    override suspend fun setSpeechRate(rate: Float) = change { it.copy(speechRate = rate) }
    override suspend fun setAutoPlayTts(isOn: Boolean) = change { it.copy(autoPlayTts = isOn) }
    override suspend fun setRoundSize(size: Int) = change { it.copy(roundSize = size) }
    override suspend fun setNewPerDay(limit: Int?) = change { it.copy(newPerDay = limit) }
    override suspend fun setDailyGoal(goal: Int) = change { it.copy(dailyGoal = goal) }
    override suspend fun setReminder(reminder: Reminder) = change { it.copy(reminder = reminder) }
    override suspend fun setEffects(isOn: Boolean) = change { it.copy(effects = isOn) }
}
