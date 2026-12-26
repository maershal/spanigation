package io.github.maershal.spanigation.domain.exercises

/**
 * SHA-256 hashes (LF line endings) of exercise JSON files approved by the owner after a clean spanish-checker report.
 * Key is the file ID without ".json". Never add a hash here without the owner's explicit consent to that exact text.
 */
val APPROVED_EXERCISES: Map<String, String> = mapOf(
    "ally-or-traitor" to "24f5bb9f7a5fe3d9dbe277fec6d2b4472301dfc6b2b296639d381ff9872a02aa",
    "domino" to "06c46bf7ce679f661bf6f437e2d63d8867fd8050ceae72781b0bd02f97e943b4",
    "guide-quiz-czasowniki-z-przyimkami" to "bff59218db9b74519e924d18c53ff6e37813884ce46ccb63d3c32b22873d8ee4",
    "guide-quiz-gustar-i-podobne" to "0b059790f0715ded9123c0a72619defd2c13bd9bef7d2457b743a28e3fe25e4e",
    "guide-quiz-muy-czy-mucho" to "e3d6a2f04433b8d4d03c7ff3b97e33993e59e22659683561a9172258aae9535f",
    "guide-quiz-od-kiedy-hace-desde" to "933c1ed50f3811cf1910ad69d157ce56bf419a34cd8c34f1c351cca85f19275f",
    "guide-quiz-przyimki-podstawowe" to "feb4cd8614e6e5e5bb72d41a8cb5dbc082434ed3814b9d3b651b1a969b9e0d25",
    "guide-quiz-saber-vs-conocer" to "c7449af727ebfac2e1efd21ec7f87e32c61bebd58c779608b82104982b7ec38d",
    "guide-quiz-zaimki-lo-la-le" to "ed92adad85c7f2c8290bb64f8902271996a431ff33b0a4ebc06e01c80bbdb7eb",
)
