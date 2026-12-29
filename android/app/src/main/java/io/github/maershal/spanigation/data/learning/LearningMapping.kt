package io.github.maershal.spanigation.data.learning

import io.github.maershal.spanigation.data.db.AttemptEntity
import io.github.maershal.spanigation.data.db.AttemptResult
import io.github.maershal.spanigation.data.db.EventRow
import io.github.maershal.spanigation.data.db.FormMistakeRow
import io.github.maershal.spanigation.data.db.OccurrenceEntity
import io.github.maershal.spanigation.data.db.PlanningStateRow
import io.github.maershal.spanigation.data.db.ReviewStateEntity
import io.github.maershal.spanigation.data.db.SessionEntity
import io.github.maershal.spanigation.data.db.SessionKind
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.learning.AnswerSource
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Memory
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.ReviewEvent
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.Json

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

/** Quizzes are one group, however they are answered. */
internal fun sourceOf(kind: ItemKind, method: AnswerMethod): AnswerSource = when {
    kind == ItemKind.EXERCISE -> AnswerSource.QUIZ
    else -> when (method) {
        AnswerMethod.IN_MIND -> AnswerSource.SELF_ASSESSED
        AnswerMethod.TYPED -> AnswerSource.TYPED
        AnswerMethod.MULTIPLE_CHOICE -> AnswerSource.MULTIPLE_CHOICE
        AnswerMethod.AUDIO_ONLY -> AnswerSource.AUDIO_ONLY
        AnswerMethod.SPOKEN -> AnswerSource.SPOKEN
    }
}

internal fun AttemptEntity.toDomain() = Attempt(
    seq = seq,
    occurrence = OccurrenceKey(sessionId, position),
    item = ItemKey(kind, itemId),
    grade = result.toGrade(),
    source = sourceOf(kind, answerMethod),
    helped = helped,
    gradedAt = Instant.ofEpochMilli(gradedAt),
    zone = ZoneId.of(zoneId),
    day = LocalDate.ofEpochDay(localDay),
    isVoided = voidedAt != null,
)

internal fun EventRow.toEvent() =
    ReviewEvent(seq, LocalDate.ofEpochDay(localDay), isHit = result == AttemptResult.CORRECT, helped, answerMethod)

internal fun ReviewStateEntity.toDomain() = ReviewState(step, LocalDate.ofEpochDay(dueDay), lastSeq, memoryOf(stability, difficulty, lastDay))

internal fun PlanningStateRow.toState() =
    ReviewState(step, LocalDate.ofEpochDay(dueDay), lastSeq, memoryOf(stability, difficulty, lastDay))

private fun memoryOf(stability: Long?, difficulty: Long?, lastDay: Long?): Memory? {
    if (stability == null || difficulty == null || lastDay == null) return null
    return Memory(stability, difficulty, LocalDate.ofEpochDay(lastDay))
}

internal fun ReviewState.toEntity(item: ItemKey) =
    ReviewStateEntity(
        item.kind, item.id, step, dueDay.toEpochDay(), lastSeq,
        memory?.stability, memory?.difficulty, memory?.lastDay?.toEpochDay(),
    )

internal fun OccurrenceEntity.frozenAnswers(): List<String> = Json.decodeFromString(answerSnapshot)

internal fun OccurrenceEntity.unfoldedForms(): Set<String>? = openBookForms?.let { Json.decodeFromString(it) }

/** Null when there are none. */
internal fun matchedFormIds(ids: List<String>): String? = ids.sorted().ifEmpty { null }?.let { Json.encodeToString(it) }

/** Null when the grade is older than the column, or names only tenses that this version does not know. */
internal fun FormMistakeRow.typedForms(): List<FormSlot>? = matchedFormIds
    ?.let { Json.decodeFromString<List<String>>(it) }
    ?.mapNotNull(FormSlot::parse)?.ifEmpty { null }

internal fun SessionEntity.toDomain(questions: List<OccurrenceEntity>, position: Int) = Session(
    id = id,
    // A round of the path may hold either, so its questions decide.
    kind = questions.firstOrNull()?.kind ?: if (kind == SessionKind.QUIZ) ItemKind.EXERCISE else ItemKind.FORM,
    // The questions are frozen, so a round stays usable without its filter. Only "Repeat mistakes" then takes them all.
    filter = FilterSnapshot.decodeOrNull(filters) ?: SessionFilter(),
    correctionsOnly = correctionsOnly,
    seed = seed,
    plannerVersion = plannerVersion,
    answerMethod = answerMethod,
    questions = questions.map {
        SessionQuestion(
            key = OccurrenceKey(it.sessionId, it.position),
            item = ItemKey(it.kind, it.itemId),
            pronoun = it.pronoun,
            revision = it.contentRevision,
            answers = it.frozenAnswers(),
            substituteFor = it.substituteFor,
            phase = it.phase,
            answerMethod = it.answerMethod,
            helped = it.helped,
            draft = Draft(it.draftText, it.draftCursor, it.draftVersion),
            openBookForms = it.unfoldedForms(),
        )
    },
    position = position,
)
