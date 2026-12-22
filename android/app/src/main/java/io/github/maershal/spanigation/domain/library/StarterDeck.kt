package io.github.maershal.spanigation.domain.library

import io.github.maershal.spanigation.domain.content.PackIssue

/** Who vouches for content. Decided on this device or at build time, never read from a pack. */
enum class ContentTrust { EXAMPLE, APPROVED }

/**
 * One exact text of a pack. [contentHash] tells releases apart, whatever line endings they were checked out with.
 * It says nothing about whether the Spanish is right.
 */
data class PackRelease(val packId: String, val contentHash: String)

/**
 * The only release of the bundled deck approved by the owner after clean spanish-checker reports (decisions 26, 37
 * and 99). Never copy a new hash here just to make a test or a build pass: a changed deck first needs a new report
 * and the owner's consent to that very text.
 */
val APPROVED_STARTER_DECK = PackRelease(
    packId = "talia-startowa-01",
    contentHash = "53594783d87dbe8e1f18a3f6d45f4ef01b8b8d981df8dd5e6d04ab78cecc3703",
)

/** Null means that the deck must not be loaded: the everyday build shows only approved content. */
fun starterDeckTrust(bundled: PackRelease, isTrialBuild: Boolean): ContentTrust? = when {
    bundled == APPROVED_STARTER_DECK -> ContentTrust.APPROVED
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
