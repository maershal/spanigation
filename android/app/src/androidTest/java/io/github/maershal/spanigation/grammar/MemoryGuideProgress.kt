package io.github.maershal.spanigation.grammar

import io.github.maershal.spanigation.domain.grammar.GuideProgressRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class MemoryGuideProgress(vararg read: String) : GuideProgressRepository {
    override val readIds = MutableStateFlow(read.toSet())

    override suspend fun setRead(guideId: String, isRead: Boolean) = readIds.update { if (isRead) it + guideId else it - guideId }
}
