package io.github.maershal.spanigation.data.learning

import androidx.room.withTransaction
import io.github.maershal.spanigation.data.db.OccurrenceEntity
import io.github.maershal.spanigation.data.db.PlanningStateRow
import io.github.maershal.spanigation.data.db.SessionEntity
import io.github.maershal.spanigation.data.db.SessionKind
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.db.slotOf
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.answerKey
import io.github.maershal.spanigation.domain.learning.AnswerPace
import io.github.maershal.spanigation.domain.learning.Attempt
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.GradeMoment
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
import io.github.maershal.spanigation.domain.learning.SessionRepository
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.learning.VerbTraits
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.LibraryRepository
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import java.time.Clock
import java.time.Instant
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

    override fun overview(
        kind: ItemKind,
        filter: SessionFilter,
        maxQuestions: Int,
        newPerDay: Int?,
    ): Flow<PracticeOverview> =
        combine(
            database.invalidationTracker.createFlow(*OVERVIEW_TABLES),
            timeSignals.onStart { emit(Unit) },
        ) { _, _ -> }.map {
            database.withTransaction {
                val today = today()
                val candidates = candidates(kind, filter, today)
                val maxNew = newLeft(newPerDay, today)
                val newCount = candidates.count { it.state == null }
                val statuses = candidates.map { ReviewSchedule.status(it.state, today) }
                PracticeOverview(
                    open = openSession(kind)?.takeIf { it.current != null },
                    toFix = statuses.count { it == ReviewStatus.TO_FIX },
                    due = statuses.count { it == ReviewStatus.DUE },
                    newCount = newCount,
                    nextDueDay = nextDueDay(candidates, today),
                    categories = candidates.map { it.slot.category }.distinct().sorted(),
                    nextRoundIsMixed = SessionPlanner.willNextRoundBeMixed(candidates, today, maxQuestions, maxNew),
                    roundSize = maxQuestions,
                    newToday = minOf(newCount, maxNew ?: newCount),
                )
            }
        }.distinctUntilChanged()

    override suspend fun start(request: SessionRequest): StartResult = database.withTransaction {
        val open = openSession(request.kind)
        if (open?.current != null) return@withTransaction StartResult.AlreadyOpen(open)

        val now = clock.instant()
        val today = now.atZone(zone()).toLocalDate()
        val candidates = candidates(request.kind, request.filter, today)
        val seed = newSeed()
        val plan = SessionPlanner.plan(
            PlanRequest(
                request.kind, candidates, request.correctionsOnly, today, seed, maxQuestions = request.maxQuestions,
                maxNew = newLeft(request.newPerDay, today),
            ),
        )
        if (plan.isEmpty()) return@withTransaction StartResult.NothingToAsk(nextDueDay(candidates, today))

        store(request, plan, seed, now, open)
    }

    private fun today(): LocalDate = clock.instant().atZone(zone()).toLocalDate()

    override suspend fun secondsPerCard(method: AnswerMethod): Double {
        val grades = dao.gradeMoments(method, AnswerPace.HISTORY)
            .map { GradeMoment(it.sessionId, it.startedAt, it.gradedAt, it.kind, it.answerMethod) }
        return AnswerPace.secondsPerCard(AnswerPace.times(grades, method), method)
    }

    private suspend fun newLeft(newPerDay: Int?, today: LocalDate): Int? =
        newPerDay?.let { (it - dao.countFormsStartedOn(today.toEpochDay())).coerceAtLeast(0) }

    override suspend fun startSniper(formIds: List<String>, answerMethod: AnswerMethod): StartResult {
        val ids = formIds.toSet()
        require(ids.size in 1..SessionPlanner.MAX_QUESTIONS) { "A sniper round of ${ids.size} forms" }
        return database.withTransaction {
            val open = openSession(ItemKind.FORM)
            if (open?.current != null) return@withTransaction StartResult.AlreadyOpen(open)

            val candidates = namedForms(ids)
            if (candidates.isEmpty()) return@withTransaction StartResult.NothingToAsk(null)
            val seed = newSeed()
            // Advanced tenses too, so that "Powtórz błędy" after the round finds every form of it.
            val filter = SessionFilter(FormFilter(withAdvanced = true), formIds = ids)
            val request = SessionRequest(ItemKind.FORM, filter, answerMethod = answerMethod)
            store(request, SessionPlanner.planAll(candidates, seed), seed, clock.instant(), open)
        }
    }

    override suspend fun startCourse(
        kind: ItemKind,
        itemIds: List<String>,
        stepId: String,
        answerMethod: AnswerMethod,
        isCheck: Boolean,
    ): StartResult {
        val ids = itemIds.toSet()
        require(ids.size in 1..SessionPlanner.MAX_QUESTIONS) { "A round of the path with ${ids.size} questions" }
        return database.withTransaction {
            val open = openSession(SessionKind.COURSE)
            if (open?.current != null) return@withTransaction StartResult.AlreadyOpen(open)

            val filter = SessionFilter(
                forms = FormFilter(withAdvanced = true),
                formIds = if (kind == ItemKind.FORM) ids else emptySet(),
                exerciseIds = if (kind == ItemKind.EXERCISE) ids else emptySet(),
                courseStepId = stepId,
                isCourseCheck = isCheck,
            )
            val candidates = if (kind == ItemKind.FORM) namedForms(ids) else candidates(kind, filter, today())
            if (candidates.isEmpty()) return@withTransaction StartResult.NothingToAsk(null)
            val seed = newSeed()
            val request = SessionRequest(kind, filter, answerMethod = answerMethod)
            store(request, SessionPlanner.planAll(candidates, seed), seed, clock.instant(), open, SessionKind.COURSE)
        }
    }

    override suspend fun resumeCourse(): Session? = database.withTransaction { openSession(SessionKind.COURSE) }

    /** Call it in a transaction. [finished] is an open round without any question left. */
    private suspend fun store(
        request: SessionRequest,
        plan: List<PlannedQuestion>,
        seed: Long,
        now: Instant,
        finished: Session?,
        sessionKind: SessionKind = request.kind.toSessionKind(),
    ): StartResult.Started {
        // A round whose summary was never dismissed must not block a new one.
        finished?.let { closeAndClear(it.id) }
        val row = SessionEntity(
            id = UUID.randomUUID().toString(),
            kind = sessionKind,
            openKind = sessionKind,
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
        dao.insertOccurrences(plan.mapIndexed { position, question -> question.toEntity(row, position, request.filter) })
        return StartResult.Started(checkNotNull(openSession(sessionKind)))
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

    override suspend fun reveal(question: OccurrenceKey, shownAs: AnswerMethod): Boolean = database.withTransaction {
        val row = currentOf(question)
        if (row?.phase != OccurrencePhase.QUESTION || row.answerMethod == AnswerMethod.TYPED) return@withTransaction false
        if (shownAs != AnswerMethod.IN_MIND && (shownAs != row.answerMethod || !shownAs.isSelfAssessed)) {
            return@withTransaction false
        }
        if (shownAs != row.answerMethod) dao.setQuestionMethod(question.sessionId, question.position, shownAs)
        dao.setPhase(question.sessionId, question.position, OccurrencePhase.REVEALED)
        true
    }

    override suspend fun saveDraft(question: OccurrenceKey, draft: Draft): Boolean =
        dao.saveDraft(question.sessionId, question.position, draft.text, draft.cursor, draft.version) == 1

    override suspend fun recordHelp(question: OccurrenceKey): Boolean = database.withTransaction {
        if (currentOf(question)?.phase != OccurrencePhase.QUESTION) return@withTransaction false
        dao.setHelped(question.sessionId, question.position)
        true
    }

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

    private suspend fun openSession(kind: ItemKind): Session? = openSession(kind.toSessionKind())

    /** Reads the open round after skipping every current question that can no longer be asked as planned. */
    private suspend fun openSession(kind: SessionKind): Session? {
        val row = dao.openSession(kind) ?: return null
        val questions = dao.occurrences(row.id).toMutableList()
        val filter = FilterSnapshot.decodeOrNull(row.filters) ?: SessionFilter()
        var position = row.currentPosition
        while (true) {
            val question = questions.getOrNull(position) ?: break
            // Skipped earlier, and met again because the grade before it was taken back.
            if (question.phase == OccurrencePhase.SKIPPED) {
                position++
                continue
            }
            val isUngraded = question.phase == OccurrencePhase.QUESTION || question.phase == OccurrencePhase.REVEALED
            if (!isUngraded || currentAnswers(question.kind, question.itemId, filter) == question.frozenAnswers()) break
            dao.setPhase(row.id, position, OccurrencePhase.SKIPPED)
            questions[position] = question.copy(phase = OccurrencePhase.SKIPPED, draftText = "", draftCursor = 0)
            position++
        }
        if (position != row.currentPosition) dao.moveTo(row.id, position)
        return row.toDomain(questions, position)
    }

    /** Active forms with these IDs, also those switched off in practice. */
    private suspend fun namedForms(ids: Set<String>): List<PlanCandidate> {
        val states = dao.statesForPlanning(ItemKind.FORM).associateBy { it.itemId }
        val today = today()
        return dao.activeForms(ids).map {
            candidate(it.id, slotOf(it.verbId, it.category, it.person), it.revision, FormFilter(), states[it.id], today)
        }
    }

    private suspend fun candidates(kind: ItemKind, filter: SessionFilter, today: LocalDate): List<PlanCandidate> {
        val states = dao.statesForPlanning(kind).associateBy { it.itemId }
        return when (kind) {
            ItemKind.FORM -> {
                val verbs = database.libraryDao().verbTraits().associate { it.id to VerbTraits.of(it.lemma, it.pronominal, it.rank) }
                library.formCandidates(filter.forms)
                    .filter { filter.formIds.isEmpty() || it.formId in filter.formIds }
                    .map {
                        val verb = verbs.getValue(it.slot.verbId)
                        candidate(it.formId, it.slot, it.revision, filter.forms, states[it.formId], today, verb)
                    }
            }
            ItemKind.EXERCISE -> {
                val latest = dao.latestByTarget().associate { it.formId to it.lastSeq }
                library.exerciseCandidates(filter.forms, filter.levels, filter.topics)
                    .filter { filter.exerciseIds.isEmpty() || it.exerciseId in filter.exerciseIds }.map { exercise ->
                    val state = states[exercise.exerciseId]?.toState()
                    PlanCandidate(
                        item = ItemKey(kind, exercise.exerciseId),
                        slot = exercise.target,
                        revision = exercise.revision,
                        // The sentence decides who it is about; a drawn cue could contradict it.
                        pronouns = emptyList(),
                        state = state,
                        targetLastSeq = latest[exercise.target.formId],
                        chance = ReviewSchedule.chance(state, today),
                    )
                }
            }
        }
    }

    private fun candidate(
        formId: String,
        slot: FormSlot,
        revision: Int,
        filter: FormFilter,
        known: PlanningStateRow?,
        today: LocalDate,
        verb: VerbTraits? = null,
    ): PlanCandidate {
        val state = known?.toState()
        return PlanCandidate(
            item = ItemKey(ItemKind.FORM, formId),
            slot = slot,
            revision = revision,
            pronouns = filter.allowedPronouns(slot).orEmpty(),
            state = state,
            lastPronoun = known?.pronoun,
            verb = verb,
            chance = ReviewSchedule.chance(state, today),
        )
    }

    private fun nextDueDay(candidates: List<PlanCandidate>, today: LocalDate): LocalDate? = candidates
        .mapNotNull { it.state }
        .filter { ReviewSchedule.status(it, today) == ReviewStatus.SCHEDULED }
        .minOfOrNull { it.dueDay }

    /** Empty when the content is withdrawn. The answers of the target form of an exercise come first. */
    private suspend fun currentAnswers(kind: ItemKind, itemId: String, filter: SessionFilter): List<String> {
        val formId = if (kind == ItemKind.FORM) itemId else dao.activeTargetForm(itemId)
        val answers = formId?.let { dao.activeAnswers(it) }.orEmpty()
        if (kind == ItemKind.FORM || answers.isEmpty()) return answers
        return (answers + alternatives(itemId, checkNotNull(formId), filter)).distinctBy(::answerKey)
    }

    /**
     * Answers of the other accepted forms, as far as the hints let them in: with the tense in sight only that tense is
     * right, and with both hints in sight nothing but the target form.
     */
    private suspend fun alternatives(exerciseId: String, targetForm: String, filter: SessionFilter): List<String> {
        if (!filter.hideCategory && !filter.hidePerson) return emptyList()
        val permission = dao.currentHintPermission(exerciseId) ?: return emptyList()
        val hidesCategory = filter.hideCategory && permission.canHideCategory
        val hidesPerson = filter.hidePerson && permission.canHidePerson
        if (!hidesCategory && !hidesPerson) return emptyList()
        val shownCategory = if (hidesCategory) null else dao.categoryOf(targetForm)
        return dao.activeAlternatives(exerciseId).filter { shownCategory == null || it.category == shownCategory }.map { it.text }
    }

    private suspend fun PlannedQuestion.toEntity(session: SessionEntity, position: Int, filter: SessionFilter): OccurrenceEntity {
        val answers = currentAnswers(item.kind, item.id, filter)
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
            "sessions", "session_occurrences", "attempts", "review_states", "practice_exclusions", "favorites",
            // A set may be narrowed to kinds of changes.
            "builds", "build_blocks",
        )
    }
}

private fun ItemKind.toSessionKind() = when (this) {
    ItemKind.FORM -> SessionKind.PRACTICE
    ItemKind.EXERCISE -> SessionKind.QUIZ
}
