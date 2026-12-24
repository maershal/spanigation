package io.github.maershal.spanigation.domain.grammar

interface GrammarRepository {
    /** All guides, the easiest first. Fails as a whole when any of them is broken. */
    suspend fun guides(): List<GrammarGuide>
}
