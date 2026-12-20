package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.PackIssue

/** Who vouches for content. Decided on this device or at build time, never read from a pack. */
enum class ContentTrust { EXAMPLE, APPROVED }

/** Null means that the deck must not be loaded: the everyday build shows only approved content. */
fun starterDeckTrust(languageApproved: Boolean, isTrialBuild: Boolean): ContentTrust? = when {
    languageApproved -> ContentTrust.APPROVED
    isTrialBuild -> ContentTrust.EXAMPLE
    else -> null
}

sealed interface StarterDeckState {
    data object Preparing : StarterDeckState

    /** [loadedNow] is false when an earlier start had already stored the deck. */
    data class Ready(val loadedNow: Boolean) : StarterDeckState

    data object AwaitingApproval : StarterDeckState

    /** Nothing was stored. [issues] is empty when the failure was not about the content. */
    data class Failed(val issues: List<PackIssue> = emptyList()) : StarterDeckState
}
