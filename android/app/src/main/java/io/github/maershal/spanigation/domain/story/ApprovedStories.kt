package io.github.maershal.spanigation.domain.story

/**
 * SHA-256 hashes (LF line endings) of story JSON files approved by the owner after a clean spanish-checker report.
 * Key is the file ID without ".json". Never add a hash here without the owner's explicit consent to that exact text.
 */
val APPROVED_STORIES: Map<String, String> = mapOf(
    "historia-01" to "eb483077188b9a146aa75b258cecd3c2b28687a5307fb89994fad08fdd413f5a",
    "historia-02" to "4b1616beb8e850b3cbddf7c23661c7f0e7d6e88590c2158f66dc9591588166de",
    "historia-03" to "4e77bfbe4b2712f3dc87e953a7ca9a39a85a37926372bd946716f2dbb7e1d3a5",
    "historia-04" to "33aff0650bd4624125d38cc1e7d7fff2f1c4e5639d9b478a10f6dbe8fa500140",
    "historia-05" to "5d73f1d499cf9e039a83f5a027046a6721ad2f32fc8e02a52bccecde0985e768",
    "historia-06" to "19782db0ae060c6714a40de2edc6c746aafb5fc7abd4210a79801ad22a4aac4e",
    "historia-07" to "1af7d0ba300916e1eb2334c514066acbd5fb20b154c6bc4efb7fa0ed2dfb4db0",
)
