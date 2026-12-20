package io.github.maershal.spanigation.data.learning

import io.github.maershal.spanigation.data.db.AttemptEntity
import io.github.maershal.spanigation.data.db.AttemptResult
import io.github.maershal.spanigation.data.db.EventRow
import io.github.maershal.spanigation.data.db.ReviewStateEntity
import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.ReviewEvent
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One column holds both the result and the kind of mistake, so they can never contradict each other. */
internal fun Grade.toResult(): AttemptResult = when (this) {
    Grade.Hit -> AttemptResult.CORRECT
    is Grade.Miss -> when (mistake) {
        Mistake.OTHER -> AttemptResult.WRONG
        Mistake.ACCENT -> AttemptResult.ACCENT
        Mistake.OTHER_FORM -> AttemptResult.OTHER_FORM
        Mistake.DONT_KNOW -> AttemptResult.DONT_KNOW
    }
}

internal fun AttemptResult.toGrade(): Grade = when (this) {
    AttemptResult.CORRECT -> Grade.Hit
    AttemptResult.WRONG -> Grade.Miss(Mistake.OTHER)
    AttemptResult.ACCENT -> Grade.Miss(Mistake.ACCENT)
    AttemptResult.OTHER_FORM -> Grade.Miss(Mistake.OTHER_FORM)
    AttemptResult.DONT_KNOW -> Grade.Miss(Mistake.DONT_KNOW)
}

internal fun AttemptEntity.toDomain() = Attempt(
    seq = seq,
    occurrence = OccurrenceKey(sessionId, position),
    item = ItemKey(kind, itemId),
    grade = result.toGrade(),
    source = when {
        kind == ItemKind.EXERCISE -> AnswerSource.QUIZ
        answerMethod == AnswerMethod.TYPED -> AnswerSource.TYPED
        else -> AnswerSource.SELF_ASSESSED
    },
    helped = helped,
    gradedAt = Instant.ofEpochMilli(gradedAt),
    zone = ZoneId.of(zoneId),
    day = LocalDate.ofEpochDay(localDay),
    isVoided = voidedAt != null,
)

internal fun EventRow.toEvent() =
    ReviewEvent(seq, LocalDate.ofEpochDay(localDay), isHit = result == AttemptResult.CORRECT, helped)

internal fun ReviewStateEntity.toDomain() = ReviewState(step, LocalDate.ofEpochDay(dueDay), lastSeq)

internal fun ReviewState.toEntity(item: ItemKey) =
    ReviewStateEntity(item.kind, item.id, step, dueDay.toEpochDay(), lastSeq)
