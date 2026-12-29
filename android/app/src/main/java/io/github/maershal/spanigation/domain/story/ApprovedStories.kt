package io.github.maershal.spanigation.domain.story

/**
 * SHA-256 hashes (LF line endings) of story JSON files approved by the owner after a clean spanish-checker report.
 * Key is the file ID without ".json". Never add a hash here without the owner's explicit consent to that exact text.
 */
val APPROVED_STORIES: Map<String, String> = mapOf(
    "historia-01" to "eb483077188b9a146aa75b258cecd3c2b28687a5307fb89994fad08fdd413f5a",
    "historia-02" to "4b1616beb8e850b3cbddf7c23661c7f0e7d6e88590c2158f66dc9591588166de",
)
