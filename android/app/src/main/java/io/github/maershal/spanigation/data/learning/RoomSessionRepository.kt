package io.github.maershal.spanigation.data.learning

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.OccurrenceEntity
import io.github.maershal.spanigation.data.db.PlanningStateRow
import io.github.maershal.spanigation.data.db.SessionEntity
import io.github.maershal.spanigation.data.db.SessionKind
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.ItemKey
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.OccurrenceKey
import io.github.maershal.spanigation.domain.learning.OccurrencePhase
import io.github.maershal.spanigation.domain.learning.PlanCandidate
import io.github.maershal.spanigation.domain.learning.PlanRequest
import io.github.maershal.spanigation.domain.learning.PlannedQuestion
import io.github.maershal.spanigation.domain.learning.PracticeOverview
import io.github.maershal.spanigation.domain.learning.ReviewSchedule
import io.github.maershal.spanigation.domain.learning.ReviewState
import io.github.maershal.spanigation.domain.learning.ReviewStatus
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionFilter
import io.github.maershal.spanigation.domain.learning.SessionPlanner
import io.github.maershal.spanigation.domain.learning.SessionQuestion
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.serialization.json.Json

/**
 * [library] must read from the same [database], so that a plan and its content come from one transaction.
 * [timeSignals] emits whenever the local date may have changed without any write to the database.
 */
class RoomSessionRepository(
    private val database: SpanigationDatabase,
    private val library: LibraryRepository,
    private val clock: Clock,
    private val zone: () -> ZoneId,
    private val timeSignals: Flow<Unit> = emptyFlow(),
    private val newSeed: () -> Long,
) : SessionRepository {
    private val dao = database.learningDao()

    override fun overview(kind: ItemKind, filter: SessionFilter): Flow<PracticeOverview> =
        combine(
            database.invalidationTracker.createFlow(*OVERVIEW_TABLES),
            timeSignals.onStart { emit(Unit) },
        ) { _, _ -> }.map {
            database.withTransaction {
                val today = clock.instant().atZone(zone()).toLocalDate()
                val candidates = candidates(kind, filter)
                val statuses = candidates.map { ReviewSchedule.status(it.state, today) }
                PracticeOverview(
                    open = openSession(kind)?.takeIf { it.current != null },
                    toFix = statuses.count { it == ReviewStatus.TO_FIX },
                    available = statuses.count { it != ReviewStatus.SCHEDULED },
                    nextDueDay = nextDueDay(candidates, today),
                    categories = candidates.map { it.slot.category }.distinct().sorted(),
                    nextRoundIsMixed = isMixed(kind, candidates, today),
                )
            }
        }.distinctUntilChanged()

    /**
     * Whether the next round would really hold several verbs and several persons. The seed only breaks ties,
     * so any one shows how varied a round can be.
     */
    private fun isMixed(kind: ItemKind, candidates: List<PlanCandidate>, today: LocalDate): Boolean {
        val round = SessionPlanner.plan(PlanRequest(kind, candidates, correctionsOnly = false, today, seed = 0))
        val verbs = round.map { it.slot.verbId }.distinct()
        val persons = round.map { it.slot.person }.filter { it != Person.NONE }.distinct()
        return verbs.size > 1 && persons.size > 1
    }

    override suspend fun start(request: SessionRequest): StartResult = database.withTransaction {
        val open = openSession(request.kind)
        if (open?.current != null) return@withTransaction StartResult.AlreadyOpen(open)

        val now = clock.instant()
        val today = now.atZone(zone()).toLocalDate()
        val candidates = candidates(request.kind, request.filter)
        val seed = newSeed()
        val plan = SessionPlanner.plan(PlanRequest(request.kind, candidates, request.correctionsOnly, today, seed))
        if (plan.isEmpty()) return@withTransaction StartResult.NothingToAsk(nextDueDay(candidates, today))

        // Nothing is left to answer there, so a round whose summary was never dismissed must not block a new one.
        open?.let { closeAndClear(it.id) }
        val row = SessionEntity(
            id = UUID.randomUUID().toString(),
            kind = request.kind.toSessionKind(),
            openKind = request.kind.toSessionKind(),
            correctionsOnly = request.correctionsOnly,
            filters = FilterSnapshot.encode(request.filter),
            seed = seed,
            plannerVersion = SessionPlanner.VERSION,
            answerMethod = request.answerMethod,
            currentPosition = 0,
            startedAt = now.toEpochMilli(),
            endedAt = null,
        )
        dao.insertSession(row)
        dao.insertOccurrences(plan.mapIndexed { position, question -> question.toEntity(row, position) })
        StartResult.Started(checkNotNull(openSession(request.kind)))
    }

    override suspend fun resume(kind: ItemKind): Session? = database.withTransaction { openSession(kind) }

    override suspend fun setAnswerMethod(sessionId: String, method: AnswerMethod): Boolean = database.withTransaction {
        val session = dao.session(sessionId)?.takeIf { it.openKind != null } ?: return@withTransaction false
        val current = dao.occurrence(sessionId, session.currentPosition)
        if (current?.phase != OccurrencePhase.QUESTION) return@withTransaction false
        dao.setSessionMethod(sessionId, method)
        dao.setQuestionMethods(sessionId, session.currentPosition, method)
        true
    }

    override suspend fun reveal(question: OccurrenceKey): Boolean = database.withTransaction {
        val row = currentOf(question)
        if (row?.phase != OccurrencePhase.QUESTION || row.answerMethod != AnswerMethod.IN_MIND) {
            return@withTransaction false
        }
        dao.setPhase(question.sessionId, question.position, OccurrencePhase.REVEALED)
        true
    }

    override suspend fun saveDraft(question: OccurrenceKey, draft: Draft): Boolean =
        dao.saveDraft(question.sessionId, question.position, draft.text, draft.cursor, draft.version) == 1

    override suspend fun openBook(question: OccurrenceKey): Boolean = database.withTransaction {
        val row = currentOf(question) ?: return@withTransaction false
        val formId = askedForm(row) ?: return@withTransaction false
        if (row.openBookForms == null) {
            dao.openBook(question.sessionId, question.position, Json.encodeToString(setOf(formId)))
        }
        true
    }

    override suspend fun setUnfolded(question: OccurrenceKey, formId: String, isUnfolded: Boolean): Boolean =
        database.withTransaction {
            val row = currentOf(question) ?: return@withTransaction false
            val forms = row.unfoldedForms() ?: return@withTransaction false
            val asked = askedForm(row) ?: return@withTransaction false
            if (!dao.areOnOnePage(asked, formId)) return@withTransaction false
            val changed = if (isUnfolded) forms + formId else forms - formId
            dao.setBookForms(question.sessionId, question.position, Json.encodeToString(changed)) == 1
        }

    override suspend fun closeBook(question: OccurrenceKey): Boolean = database.withTransaction {
        currentOf(question) != null && dao.setBookForms(question.sessionId, question.position, null) == 1
    }

    override suspend fun advance(question: OccurrenceKey): Boolean = database.withTransaction {
        if (currentOf(question)?.phase != OccurrencePhase.CHECKED) return@withTransaction false
        dao.setPhase(question.sessionId, question.position, OccurrencePhase.DONE)
        dao.moveTo(question.sessionId, question.position + 1)
        true
    }

    override suspend fun attempts(sessionId: String): List<Attempt> = dao.validAttempts(sessionId).map { it.toDomain() }

    override suspend fun close(sessionId: String): Boolean = database.withTransaction { closeAndClear(sessionId) }

    /** Call it in a transaction. Grades, frozen answers and everything else about the round stay. */
    private suspend fun closeAndClear(sessionId: String): Boolean {
        if (dao.closeSession(sessionId, clock.millis()) == 0) return false
        dao.clearDrafts(sessionId)
        return true
    }

    /** The stored question, or null unless an open round is at it right now. */
    private suspend fun currentOf(question: OccurrenceKey): OccurrenceEntity? {
        val session = dao.session(question.sessionId)
        if (session?.openKind == null || session.currentPosition != question.position) return null
        return dao.occurrence(question.sessionId, question.position)
    }

    /** The form at which the book of this question opens. */
    private suspend fun askedForm(row: OccurrenceEntity): String? =
        if (row.kind == ItemKind.FORM) row.itemId else dao.targetForm(row.itemId)

    /** Reads the open round after skipping every current question that can no longer be asked as planned. */
    private suspend fun openSession(kind: ItemKind): Session? {
        val row = dao.openSession(kind.toSessionKind()) ?: return null
        val questions = dao.occurrences(row.id).toMutableList()
        var position = row.currentPosition
        while (true) {
            val question = questions.getOrNull(position) ?: break
            val isUngraded = question.phase == OccurrencePhase.QUESTION || question.phase == OccurrencePhase.REVEALED
            if (!isUngraded || currentAnswers(question.kind, question.itemId) == question.frozenAnswers()) break
            dao.setPhase(row.id, position, OccurrencePhase.SKIPPED)
            questions[position] = question.copy(phase = OccurrencePhase.SKIPPED, draftText = "", draftCursor = 0)
            position++
        }
        if (position != row.currentPosition) dao.moveTo(row.id, position)
        return row.toDomain(questions, position)
    }

    private suspend fun candidates(kind: ItemKind, filter: SessionFilter): List<PlanCandidate> {
        val states = dao.statesForPlanning(kind).associateBy { it.itemId }
        return when (kind) {
            ItemKind.FORM -> library.formCandidates(filter.forms).map { form ->
                val known = states[form.formId]
                PlanCandidate(
                    item = ItemKey(kind, form.formId),
                    slot = form.slot,
                    revision = form.revision,
                    pronouns = filter.forms.allowedPronouns(form.slot).orEmpty(),
                    state = known?.toState(),
                    lastPronoun = known?.pronoun,
                )
            }
            ItemKind.EXERCISE -> {
                val latest = dao.latestByTarget().associate { it.formId to it.lastSeq }
                library.exerciseCandidates(filter.forms, filter.levels, filter.topics).map { exercise ->
                    PlanCandidate(
                        item = ItemKey(kind, exercise.exerciseId),
                        slot = exercise.target,
                        revision = exercise.revision,
                        // The sentence decides who it is about; a drawn cue could contradict it.
                        pronouns = emptyList(),
                        state = states[exercise.exerciseId]?.toState(),
                        targetLastSeq = latest[exercise.target.formId],
                    )
                }
            }
        }
    }

    private fun nextDueDay(candidates: List<PlanCandidate>, today: LocalDate): LocalDate? = candidates
        .mapNotNull { it.state }
        .filter { ReviewSchedule.status(it, today) == ReviewStatus.SCHEDULED }
        .minOfOrNull { it.dueDay }

    /**
     * Empty when the content is withdrawn. For an exercise these are the answers of the target form only,
     * which is right as long as the question states the tense.
     */
    private suspend fun currentAnswers(kind: ItemKind, itemId: String): List<String> {
        val formId = if (kind == ItemKind.FORM) itemId else dao.activeTargetForm(itemId)
        return formId?.let { dao.activeAnswers(it) }.orEmpty()
    }

    private suspend fun PlannedQuestion.toEntity(session: SessionEntity, position: Int): OccurrenceEntity {
        val answers = currentAnswers(item.kind, item.id)
        check(answers.isNotEmpty()) { "A planned question has no answer" }
        return OccurrenceEntity(
            sessionId = session.id,
            position = position,
            kind = item.kind,
            itemId = item.id,
            substituteFor = substituteFor,
            contentRevision = revision,
            answerSnapshot = Json.encodeToString(answers),
            pronoun = pronoun,
            phase = OccurrencePhase.QUESTION,
            answerMethod = session.answerMethod,
            helped = false,
            draftText = "",
            draftCursor = 0,
            draftVersion = 0,
            openBookForms = null,
        )
    }

    private companion object {
        val OVERVIEW_TABLES = arrayOf(
            "verbs", "forms", "answers", "exercises", "exercise_forms",
            "sessions", "session_occurrences", "attempts", "review_states", "practice_exclusions",
        )
    }
}

private fun ItemKind.toSessionKind() = when (this) {
    ItemKind.FORM -> SessionKind.PRACTICE
    ItemKind.EXERCISE -> SessionKind.QUIZ
}

private fun PlanningStateRow.toState() = ReviewState(step, LocalDate.ofEpochDay(dueDay), lastSeq)

private fun OccurrenceEntity.frozenAnswers(): List<String> = Json.decodeFromString(answerSnapshot)

private fun OccurrenceEntity.unfoldedForms(): Set<String>? = openBookForms?.let { Json.decodeFromString(it) }

private fun SessionEntity.toDomain(questions: List<OccurrenceEntity>, position: Int) = Session(
    id = id,
    kind = if (kind == SessionKind.QUIZ) ItemKind.EXERCISE else ItemKind.FORM,
    filter = FilterSnapshot.decode(filters),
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
