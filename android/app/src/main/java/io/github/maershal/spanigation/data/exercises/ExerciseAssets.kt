package io.github.maershal.spanigation.data.exercises

import io.github.maershal.spanigation.data.library.contentHash
import io.github.maershal.spanigation.domain.exercises.APPROVED_EXERCISES
import io.github.maershal.spanigation.domain.library.ContentTrust

/** The folder inside the assets with the files of all exercises. */
const val FOLDER = "exercises"

/** Any text but the approved one is a draft, which the exercise says on its screen. */
internal fun exerciseTrust(
    id: String,
    text: String,
    approved: Map<String, String> = APPROVED_EXERCISES,
): ContentTrust = if (approved[id] == contentHash(text)) ContentTrust.APPROVED else ContentTrust.EXAMPLE
