package io.github.maershal.spanigation.db

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.course.RoomCourseProgressRepository
import io.github.maershal.spanigation.data.gapquiz.RoomGrammarReviewRepository
import io.github.maershal.spanigation.data.grammar.DataStoreGuideProgressRepository
import io.github.maershal.spanigation.data.learning.RoomReviewRepository
import io.github.maershal.spanigation.data.learning.RoomSessionRepository
import io.github.maershal.spanigation.data.library.RoomChangeHistory
import io.github.maershal.spanigation.data.library.RoomPackImport
import io.github.maershal.spanigation.data.library.RoomSavedSetsRepository
import io.github.maershal.spanigation.data.settings.DataStoreSettingsRepository
import io.github.maershal.spanigation.domain.backup.StoredPreference
import io.github.maershal.spanigation.domain.backup.StoredPreference.BooleanValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.FloatValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.IntValue
import io.github.maershal.spanigation.domain.backup.StoredPreference.StringValue
import io.github.maershal.spanigation.domain.course.CourseMode
import io.github.maershal.spanigation.domain.course.CourseScore
import io.github.maershal.spanigation.domain.gapquiz.GapAnswer
import io.github.maershal.spanigation.domain.gapquiz.GapMethod
import io.github.maershal.spanigation.domain.gapquiz.GapQuestion
import io.github.maershal.spanigation.domain.gapquiz.GapQuiz
import io.github.maershal.spanigation.domain.gapquiz.GapQuizRepository
import io.github.maershal.spanigation.domain.grammar.TextSpan
import io.github.maershal.spanigation.domain.learning.Answer
import io.github.maershal.spanigation.domain.learning.Draft
import io.github.maershal.spanigation.domain.learning.GradingResult
import io.github.maershal.spanigation.domain.learning.ItemKind
import io.github.maershal.spanigation.domain.learning.Session
import io.github.maershal.spanigation.domain.learning.SessionRequest
import io.github.maershal.spanigation.domain.learning.StartResult
import io.github.maershal.spanigation.domain.library.ApprovalResult
import io.github.maershal.spanigation.domain.library.ChangeKind
import io.github.maershal.spanigation.domain.library.FormFilter
import io.github.maershal.spanigation.domain.library.ImportDraft
import io.github.maershal.spanigation.domain.library.PracticeTarget
import io.github.maershal.spanigation.domain.library.UndoResult
import io.github.maershal.spanigation.domain.library.VerbOrder
import io.github.maershal.spanigation.domain.reminder.Reminder
import io.github.maershal.spanigation.domain.settings.AccentPolicy
import io.github.maershal.spanigation.domain.settings.AnswerMethod
import io.github.maershal.spanigation.domain.settings.ThemeChoice
import io.github.maershal.spanigation.domain.settings.VerbLayout
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertTrue

/** A made-up owner's data for tests of the backup and of the restore. */
class SampleData(private val db: TestDatabase) {
    val sessions get() = RoomSessionRepository(db.database, db.repository, TestDatabase.clock, { ZoneOffset.UTC }) { 7L }
    val reviews get() = RoomReviewRepository(db.database, TestDatabase.clock) { ZoneOffset.UTC }
    val imports get() = RoomPackImport(db.database, db.repository, JsonContentPackReader(), TestDatabase.clock)

    suspend fun start(request: SessionRequest): Session = (sessions.start(request) as StartResult.Started).session

    suspend fun saveDraft(text: String): ImportDraft = imports.save(TestDatabase.accepted(imports.check(text)))

    suspend fun approve(sample: String) {
        val checked = TestDatabase.accepted(imports.check(TestDatabase.sample(sample)))
        assertTrue(imports.approve(imports.save(checked).id, checked, emptyMap()) is ApprovalResult.Approved)
    }

    /** At least one row in every table, and every state that a round, a pack or a draft can be in. */
    suspend fun fillDatabase() {
        db.loadStarterDeck()
        val history = RoomChangeHistory(db.database, TestDatabase.clock)
        approve("madryt-demo.json")
        approve("walencja-01.json")
        val newest = history.undoable.first().first()
        assertTrue(history.undo(history.preview(newest.batchId)!!) is UndoResult.Undone)
        db.import(EXAMPLES_PACK)
        imports.reject(saveDraft(MIXED_PACK).id)
        saveDraft(MIXED_PACK)
        db.execute("INSERT INTO not_applicable VALUES ('salir', 'imp.aff', '1sg', 'test', 1, 1, 1)")
        db.execute(
            """
            INSERT INTO hint_permissions
            SELECT id, revision, 1, 0, 1 FROM exercises WHERE active = 1 ORDER BY id LIMIT 1
            """,
        )
        db.repository.setFavorite("salir", true)
        with(RoomSavedSetsRepository(db.database.savedSetsDao(), TestDatabase.clock)) {
            // The second verb has never been in the library.
            saveList("Na zajęcia", listOf("salir", "gone"))
            val filter = FormFilter(verbIds = setOf("salir", "gone"), changeKinds = setOf(ChangeKind.STEM))
            saveSet("Trudne", filter, AnswerMethod.TYPED, questionCount = 15)
            saveSet("Zwykłe", FormFilter())
        }
        db.repository.setInPractice(PracticeTarget.VERB, "salir", false)

        val round = start(SessionRequest(ItemKind.FORM))
        val (own, taken, spoken) = round.questions
        sessions.reveal(own.key)
        reviews.grade(own.key, Answer.SelfAssessed(true))
        sessions.reveal(taken.key)
        reviews.grade(taken.key, Answer.SelfAssessed(false))
        assertTrue(reviews.undoLast(taken.key))
        reviews.grade(taken.key, Answer.SelfAssessed(true))
        sessions.setAnswerMethod(round.id, AnswerMethod.SPOKEN)
        assertTrue(reviews.grade(spoken.key, Answer.Spoken(spoken.answers)) is GradingResult.Recorded)
        sessions.advance(spoken.key)
        sessions.setAnswerMethod(round.id, AnswerMethod.TYPED)
        val mistaken = sessions.resume(ItemKind.FORM)!!.current!!
        val (verb, tense) = mistaken.item.id.split(".", limit = 2)
        assertTrue(tense, reviews.grade(mistaken.key, Answer.Typed(otherForm(verb, mistaken.answers))) is GradingResult.Recorded)
        sessions.advance(mistaken.key)
        val typed = sessions.resume(ItemKind.FORM)!!.current!!
        assertTrue(sessions.openBook(typed.key))
        assertTrue(sessions.saveDraft(typed.key, Draft("ha\"b", cursor = 2, version = 3)))
        val quiz = start(SessionRequest(ItemKind.EXERCISE, answerMethod = AnswerMethod.TYPED))
        assertTrue(sessions.saveDraft(quiz.current!!.key, Draft("fui", cursor = 1, version = 1)))
        val course = RoomCourseProgressRepository(db.database, sessions, TestDatabase.clock)
        assertTrue(course.finish(startCourse("L12").id, "L12", CourseMode.CHECK, CourseScore(9, 10)))
        startCourse("L12")
        fillGrammar()
    }

    /** One question remembered and one mistake. */
    private suspend fun fillGrammar() {
        val quizzes = object : GapQuizRepository {
            override suspend fun quizzes(): List<GapQuiz> = emptyList()
        }
        val grammar = RoomGrammarReviewRepository(db.database, quizzes, TestDatabase.clock, { ZoneOffset.UTC })
        fun question(id: String) =
            GapQuestion(id, "muy-czy-mucho", "Trabajo ___.", "mucho", listOf("muy"), "Dużo pracuję.", listOf(TextSpan("Powód.")))
        grammar.setTracked("muy-czy-mucho", true)
        grammar.record(question("mm-01"), GapAnswer("mucho", GapMethod.TYPED, isRight = true))
        grammar.record(question("mm-02"), GapAnswer("muy", GapMethod.CHOICE, isRight = false))
    }

    private suspend fun startCourse(stepId: String): Session {
        val result = sessions.startCourse(ItemKind.FORM, listOf("hablar.pret.1sg", "hablar.pret.3sg"), stepId, AnswerMethod.TYPED)
        return (result as StartResult.Started).session
    }

    /** Another form of the same verb, so that the grade names the forms that were mistaken. */
    private fun otherForm(verb: String, answers: List<String>): String =
        db.database.openHelper.readableDatabase.query(
            "SELECT text FROM answers JOIN forms ON forms.id = formId WHERE verbId = ? AND text NOT IN (${answers.joinToString { "'$it'" }}) LIMIT 1",
            arrayOf<Any>(verb),
        ).use {
            it.moveToFirst()
            it.getString(0)
        }

    suspend fun fillPreferences(settingsStore: DataStore<Preferences>, guideStore: DataStore<Preferences>) {
        with(DataStoreSettingsRepository(settingsStore)) {
            setTheme(ThemeChoice.DARK)
            setAnswerMethod(AnswerMethod.TYPED)
            setPracticeSet(FormFilter(maxRank = 100))
            setVerbOrder(VerbOrder.FREQUENCY)
            setVerbLayout(VerbLayout.GRID)
            setHideTranslation(true)
            setAccentPolicy(AccentPolicy.RETRY_ONCE)
            setSpeechRate(0.75f)
            setAutoPlayTts(true)
            setEffects(false)
            setRoundSize(15)
            setNewPerDay(null)
            setDailyGoal(50)
            setReminder(Reminder(isOn = true, time = LocalTime.of(7, 5)))
        }
        with(DataStoreGuideProgressRepository(guideStore)) {
            setRead("ser-vs-estar", true)
            setRead("por-vs-para", true)
        }
    }

    companion object {
        val TABLES = setOf(
            "answers", "attempts", "build_blocks", "builds", "categories", "changes", "course_progress", "drafts", "exercise_forms", "exercises",
            "favorites", "forms", "grammar_reviews", "grammar_tracked_guides", "hint_permissions", "import_batches", "not_applicable", "note_examples", "notes",
            "practice_exclusions", "review_states", "saved_sets", "session_occurrences", "sessions", "verb_examples", "verb_lists",
            "verbs",
        )

        /** All 15 keys. The practice set is compared as text, so a new filter field has to be added here. */
        val SETTINGS: Map<String, StoredPreference> = mapOf(
            "theme" to StringValue("DARK"),
            "answer_method" to StringValue("TYPED"),
            "practice_set" to StringValue("""{"maxRank":100}"""),
            "verb_order" to StringValue("FREQUENCY"),
            "verb_layout" to StringValue("GRID"),
            "hide_translation" to BooleanValue(true),
            "accent_policy" to StringValue("RETRY_ONCE"),
            "speech_rate" to FloatValue(0.75f),
            "auto_play_tts" to BooleanValue(true),
            "effects" to BooleanValue(false),
            "round_size" to IntValue(15),
            "new_per_day" to IntValue(0),
            "daily_goal" to IntValue(50),
            "reminder_on" to BooleanValue(true),
            "reminder_minute" to IntValue(425),
        )
    }
}
