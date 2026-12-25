package io.github.maershal.spanigation.domain.exercises

/**
 * SHA-256 hashes (LF line endings) of exercise JSON files approved by the owner after a clean spanish-checker report.
 * Key is the file ID without ".json". Never add a hash here without the owner's explicit consent to that exact text.
 */
val APPROVED_EXERCISES: Map<String, String> = mapOf(
    "ally-or-traitor" to "24f5bb9f7a5fe3d9dbe277fec6d2b4472301dfc6b2b296639d381ff9872a02aa",
    "domino" to "06c46bf7ce679f661bf6f437e2d63d8867fd8050ceae72781b0bd02f97e943b4",
)
