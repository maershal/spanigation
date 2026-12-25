package io.github.maershal.spanigation.data.learning

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.AttemptEntity
import io.github.maershal.spanigation.data.db.OccurrenceEntity
import io.github.maershal.spanigation.data.db.SessionKind
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.toDomain
import io.github.maershal.spanigation.domain.content.VerbForm
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.AnswerCheck
import io.github.maershal.spanigation.domain.learning.AnswerGrader
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Grade
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Mistake
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.RefusalReason
import io.github.maershal.spanigation.domain.learning.ReviewEvent
import io.github.maershal.spanigation.domain.learning.ReviewRepository
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.SpokenAnswer
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Clock
import java.time.ZoneId

/** [zone] is asked at every grade, because the phone can change its time zone while the app is running. */
class RoomReviewRepository(
    private val database: SpanigationDatabase,
    private val clock: Clock,
    private val zone: () -> ZoneId,
) : ReviewRepository {
    private val dao = database.learningDao()

    override suspend fun grade(
        occurrence: OccurrenceKey,
        answer: Answer,
        accents: AccentPolicy,
    ): GradingResult = database.withTransaction {
        val (sessionId, position) = occurrence
        val session = dao.session(sessionId)
        val affectsSchedule = session?.kind != SessionKind.PLACEMENT_TEST
        // First of all: a repeated command gets the stored grade, whatever has happened to the round since.
        dao.attempt(sessionId, position)?.let { earlier ->
            val state = if (affectsSchedule) dao.state(earlier.kind, earlier.itemId)?.toDomain() else null
            return@withTransaction GradingResult.AlreadyRecorded(earlier.toDomain(), state)
        }
        val question = dao.occurrence(sessionId, position)
        if (session == null || question == null) return@withTransaction refused(RefusalReason.UNKNOWN_QUESTION)
        if (session.openKind == null) return@withTransaction refused(RefusalReason.SESSION_CLOSED)
        if (session.currentPosition != position) return@withTransaction refused(RefusalReason.NOT_CURRENT)
        if (!question.accepts(answer)) return@withTransaction refused(RefusalReason.WRONG_PHASE)
        val check = when (val check = check(question, answer, accents)) {
            AnswerCheck.Blank -> return@withTransaction refused(RefusalReason.BLANK_ANSWER)
            AnswerCheck.AccentRetry -> return@withTransaction GradingResult.AccentRetry
            is AnswerCheck.Graded -> check
        }
        if (answer is Answer.Spoken && check.grade != Grade.Hit) return@withTransaction GradingResult.NotHeard
        val grade = check.grade

        val item = ItemKey(question.kind, question.itemId)
        val previous = dao.state(item.kind, item.id)?.toDomain()
        val attempt = insertAttempt(question, check, previous)
        val state = if (affectsSchedule) {
            val event = ReviewEvent(attempt.seq, attempt.day, isHit = grade == Grade.Hit, attempt.helped)
            ReviewSchedule.next(previous, event).also { dao.putState(it.toEntity(item)) }
        } else {
            null
        }
        when (answer) {
            is Answer.SelfAssessed -> {
                dao.setPhase(sessionId, position, OccurrencePhase.DONE)
                dao.moveTo(sessionId, position + 1)
            }
            // The question stays on screen with its feedback until the user goes on.
            is Answer.Typed -> dao.setChecked(sessionId, position, answer.text, answer.text.length)
            is Answer.Chosen -> dao.setChecked(sessionId, position, answer.text, answer.text.length)
            // Without the text: what was heard is right, and it is nobody's business afterwards.
            is Answer.Spoken, Answer.SpokenConfirmed, Answer.DontKnow -> dao.setPhase(sessionId, position, OccurrencePhase.CHECKED)
        }
        GradingResult.Recorded(attempt, state)
    }

    override suspend fun undoLast(question: OccurrenceKey): Boolean = database.withTransaction {
        val (sessionId, position) = question
        val row = dao.session(sessionId)?.takeIf { it.openKind != null } ?: return@withTransaction false
        val attempts = dao.validAttempts(sessionId).map { it.toDomain() }
        val session = row.toDomain(dao.occurrences(sessionId), row.currentPosition)
        if (session.undoable(attempts) != question) return@withTransaction false
        voidAttempt(attempts.last().seq)
        when (session.questions[position].answerMethod) {
            AnswerMethod.IN_MIND, AnswerMethod.AUDIO_ONLY, AnswerMethod.SPOKEN ->
                dao.returnToPhase(sessionId, position, OccurrencePhase.REVEALED)
            AnswerMethod.TYPED -> dao.returnToPhase(sessionId, position, OccurrencePhase.QUESTION)
            // The picked option is not a text to correct, so it must not wait in the field after a change of method.
            AnswerMethod.MULTIPLE_CHOICE -> dao.setPhase(sessionId, position, OccurrencePhase.QUESTION)
        }
        dao.moveTo(sessionId, position)
        true
    }

    override suspend fun voidAttempt(seq: Long): Boolean = database.withTransaction {
        if (dao.voidAttempt(seq, clock.millis()) == 0) return@withTransaction false
        val attempt = checkNotNull(dao.attempt(seq))
        val item = ItemKey(attempt.kind, attempt.itemId)
        val state = ReviewSchedule.replay(dao.events(item.kind, item.id).map { it.toEvent() })
        if (state == null) dao.deleteState(item.kind, item.id) else dao.putState(state.toEntity(item))
        true
    }

    override suspend fun state(item: ItemKey): ReviewState? = dao.state(item.kind, item.id)?.toDomain()

    override suspend fun rebuildStates() = database.withTransaction {
        dao.deleteStates()
        for ((item, events) in dao.allEvents().groupBy { ItemKey(it.kind, it.itemId) }) {
            ReviewSchedule.replay(events.map { it.toEvent() })?.let { dao.putState(it.toEntity(item)) }
        }
    }

    private fun OccurrenceEntity.accepts(answer: Answer): Boolean = when (answer) {
        is Answer.SelfAssessed -> answerMethod.isSelfAssessed && phase == OccurrencePhase.REVEALED
        is Answer.Typed, Answer.DontKnow -> answerMethod == AnswerMethod.TYPED && phase == OccurrencePhase.QUESTION
        is Answer.Spoken, Answer.SpokenConfirmed -> answerMethod == AnswerMethod.SPOKEN && phase == OccurrencePhase.QUESTION
        is Answer.Chosen -> answerMethod == AnswerMethod.MULTIPLE_CHOICE && phase == OccurrencePhase.QUESTION
    }

    /** Compares with the key frozen in the round, which is what the user was asked. */
    private suspend fun check(question: OccurrenceEntity, answer: Answer, accents: AccentPolicy): AnswerCheck = when (answer) {
        is Answer.SelfAssessed -> AnswerCheck.Graded(if (answer.knewIt) Grade.Hit else Grade.Miss(Mistake.OTHER))
        Answer.SpokenConfirmed -> AnswerCheck.Graded(Grade.Hit)
        Answer.DontKnow -> AnswerCheck.Graded(Grade.Miss(Mistake.DONT_KNOW))
        is Answer.Typed -> compare(question, answer.text, accents)
        // Every option is spelled for the user, so there is no accent to forgive.
        is Answer.Chosen -> compare(question, answer.text, AccentPolicy.STRICT)
        is Answer.Spoken -> {
            val isHit = SpokenAnswer.isHit(answer.heard, question.frozenAnswers())
            AnswerCheck.Graded(if (isHit) Grade.Hit else Grade.Miss(Mistake.OTHER))
        }
    }

    private suspend fun compare(question: OccurrenceEntity, text: String, accents: AccentPolicy): AnswerCheck {
        return AnswerGrader.check(
            typed = text,
            accepted = question.frozenAnswers(),
            otherForms = otherForms(question),
            accents = accents,
        )
    }

    private suspend fun otherForms(question: OccurrenceEntity): List<VerbForm> {
        val target = if (question.kind == ItemKind.FORM) question.itemId else dao.targetForm(question.itemId)
        return target?.let { dao.otherFormsOfVerb(it) }.orEmpty().map { it.toDomain() }
    }

    private suspend fun insertAttempt(question: OccurrenceEntity, check: AnswerCheck.Graded, previous: ReviewState?): Attempt {
        val now = clock.instant()
        val currentZone = zone()
        val row = AttemptEntity(
            sessionId = question.sessionId,
            position = question.position,
            kind = question.kind,
            itemId = question.itemId,
            result = check.grade.toResult(),
            helped = question.helped,
            answerMethod = question.answerMethod,
            gradedAt = now.toEpochMilli(),
            zoneId = currentZone.id,
            localDay = now.atZone(currentZone).toLocalDate().toEpochDay(),
            gradingVersion = AnswerGrader.VERSION,
            scheduleVersion = ReviewSchedule.VERSION,
            previousStep = previous?.step,
            previousDueDay = previous?.dueDay?.toEpochDay(),
            previousSeq = previous?.lastSeq,
            voidedAt = null,
            matchedFormIds = matchedFormIds(check.matchedForms.map { it.id }),
        )
        return row.copy(seq = dao.insertAttempt(row)).toDomain()
    }

    private fun refused(reason: RefusalReason) = GradingResult.Refused(reason)
}
