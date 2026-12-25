package io.github.maershal.spanigation.domain.grammar

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** Which guides the owner has marked as read. It never touches attempts, reviews or the goal of the day. */
interface GuideProgressRepository {
    val readIds: Flow<Set<String>>

    suspend fun setRead(guideId: String, isRead: Boolean)
}

object NoGuideProgress : GuideProgressRepository {
    override val readIds: Flow<Set<String>> = flowOf(emptySet())
    override suspend fun setRead(guideId: String, isRead: Boolean) = Unit
}
