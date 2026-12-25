package io.github.maershal.spanigation.db

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import io.github.maershal.spanigation.data.content.JsonContentPackReader
import io.github.maershal.spanigation.data.db.BatchOrigin
import io.github.maershal.spanigation.data.db.ImportBatchEntity
import io.github.maershal.spanigation.data.db.SpanigationDatabase
import io.github.maershal.spanigation.data.library.ContentInserter
import io.github.maershal.spanigation.data.library.RoomLibraryRepository
import io.github.maershal.spanigation.data.library.StarterDeckLoader
import io.github.maershal.spanigation.domain.content.PackResult
import io.github.maershal.spanigation.domain.content.PackValidator
import io.github.maershal.spanigation.domain.content.ValidPack
import io.github.maershal.spanigation.domain.library.ContentTrust
import io.github.maershal.spanigation.domain.library.APPROVED_LIBRARY
import io.github.maershal.spanigation.domain.library.PackRelease
import io.github.maershal.spanigation.domain.library.starterDeckTrust
import java.io.InputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.rules.ExternalResource

/** A real database file, separate from the one used by the app. [reopen] closes it and opens it from disk. */
class TestDatabase(private val fileName: String = FILE_NAME) : ExternalResource() {
    val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    lateinit var database: SpanigationDatabase
        private set

    val repository get() = RoomLibraryRepository(database)

    override fun before() {
        context.deleteDatabase(fileName)
        open()
    }

    override fun after() {
        database.close()
        context.deleteDatabase(fileName)
    }

    fun reopen() {
        database.close()
        open()
    }

    fun loader(
        trustOf: (PackRelease) -> ContentTrust? = { ContentTrust.EXAMPLE },
        openDeck: () -> InputStream = { appAsset(StarterDeckLoader.ASSET_PATH) },
    ) = StarterDeckLoader(database, JsonContentPackReader(), clock, trustOf, openDeck)

    suspend fun loadStarterDeck() = loader().load()

    /** The loader of the real app, with all the packs that come with it. */
    fun wholeLibraryLoader(library: List<PackRelease> = APPROVED_LIBRARY) = StarterDeckLoader(
        database, JsonContentPackReader(), clock,
        trustOf = { starterDeckTrust(it, isTrialBuild = false) },
        openDeck = { appAsset(StarterDeckLoader.ASSET_PATH) },
        library = library,
        openPack = { appAsset(StarterDeckLoader.assetPath(it)) },
    )

    /** Checks the pack against the current library, then stores it. */
    suspend fun import(text: String): Long {
        val pack = validate(text)
        return ContentInserter(database).insert(pack, batch(pack))
    }

    suspend fun validate(text: String): ValidPack {
        val parsed = accepted(JsonContentPackReader().read(text))
        return accepted(PackValidator.validate(parsed, repository.knownContent(PackValidator.missingFrom(parsed))))
    }

    fun appAsset(path: String): InputStream = context.assets.open(path)

    fun execute(sql: String) = database.openHelper.writableDatabase.execSQL(sql)

    fun long(sql: String): Long = database.openHelper.readableDatabase.query(sql).use {
        it.moveToFirst()
        it.getLong(0)
    }

    /** Acts like a full disk: the file may grow only by [extraPages] pages until it is opened again. */
    fun limitSize(extraPages: Int) {
        val limit = long("PRAGMA page_count") + extraPages
        // The limit belongs to one connection. Only inside a transaction does a query use the one that writes.
        val db = database.openHelper.writableDatabase
        db.beginTransaction()
        try {
            db.query("PRAGMA max_page_count = $limit").use { it.moveToFirst() }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Every row of every table, for checking that nothing at all has changed. */
    fun dump(): Map<String, List<String>> {
        val db = database.openHelper.readableDatabase
        val tables = db.query("SELECT name FROM sqlite_master WHERE type = 'table' ORDER BY name").use {
            buildList { while (it.moveToNext()) add(it.getString(0)) }
        }
        return tables.associateWith { table ->
            db.query("SELECT * FROM `$table` ORDER BY rowid").use { rows ->
                buildList {
                    while (rows.moveToNext()) add((0 until rows.columnCount).joinToString("|") { rows.getString(it) ?: "∅" })
                }
            }
        }
    }

    private fun open() {
        database = SpanigationDatabase.open(context, fileName)
    }

    companion object {
        const val FILE_NAME = "test-spanigation.db"
        val clock: Clock = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneOffset.UTC)

        fun sample(name: String): String = InstrumentationRegistry.getInstrumentation().context.assets
            .open("packs/$name").use { it.readBytes().decodeToString() }

        fun batch(pack: ValidPack) = ImportBatchEntity(
            packId = pack.content.id,
            titlePl = pack.content.titlePl,
            source = pack.content.source,
            origin = BatchOrigin.IMPORT,
            trust = ContentTrust.APPROVED,
            contentHash = null,
            draftId = null,
            createdAt = clock.millis(),
        )

        fun <T> accepted(result: PackResult<T>): T = when (result) {
            is PackResult.Accepted -> result.value
            is PackResult.Rejected -> throw AssertionError(result.issues.joinToString("\n"))
        }
    }
}

/** A small pack with every kind of record, several answers and forms in a deliberately mixed order. */
val MIXED_PACK = """
    {
      "schemaVersion": 1, "packId": "mixed-01", "titlePl": "Mieszana", "locale": "es-ES", "source": "test",
      "verbs": [
        {"id": "ser", "lemma": "ser", "pl": "być", "rank": 1, "regularity": "irregular", "pronominal": false},
        {"id": "ir", "lemma": "ir", "pl": "iść", "rank": 20},
        {"id": "oir", "lemma": "oír", "pl": "słyszeć"},
        {"id": "levantarse", "lemma": "levantarse", "pl": "wstawać", "regularity": "regular", "pronominal": true}
      ],
      "forms": [
        {"id": "ser.subj.impf.1sg", "verbId": "ser", "category": "subj.impf", "person": "1sg", "answers": ["fuera", "fuese"]},
        {"id": "ser.pret.1sg", "verbId": "ser", "category": "ind.pret", "person": "1sg", "answers": ["fui"]},
        {"id": "ir.pret.1sg", "verbId": "ir", "category": "ind.pret", "person": "1sg", "answers": ["fui"]},
        {"id": "ir.impf.1sg", "verbId": "ir", "category": "ind.impf", "person": "1sg", "answers": ["iba"]},
        {"id": "oir.nf.ger.none", "verbId": "oir", "category": "nf.ger", "person": "none", "answers": ["oyendo"]},
        {"id": "levantarse.pres.2pl", "verbId": "levantarse", "category": "ind.pres", "person": "2pl", "answers": ["os levantáis"]}
      ],
      "exercises": [{
        "id": "mixed-01.01", "level": "A2", "topic": "podróż", "formIds": ["ir.pret.1sg", "ir.impf.1sg"],
        "es": "Ayer ___ a Toledo.", "pl": "Wczoraj pojechałem do Toledo.", "whyPl": "Jednorazowa podróż."
      }],
      "notes": [{
        "category": "ind.impf", "meaningPl": "Sens", "cuesPl": "Wskazówki", "pitfallPl": "Pułapka", "contrastPl": "Kontrast",
        "examples": [{"es": "Iba.", "pl": "Szedłem.", "whyPl": "Tło."}, {"es": "Era.", "pl": "Był.", "whyPl": "Opis."}]
      }],
      "builds": [
        {"formId": "ser.subj.impf.1sg", "answer": "fuese", "rulePl": "Druga", "blocks": [{"op": "replace", "from": "ser", "to": "fuese"}]},
        {"formId": "ser.subj.impf.1sg", "answer": "fuera", "rulePl": "Pierwsza",
         "blocks": [{"op": "remove", "text": "ser"}, {"op": "add", "text": "fue"}, {"op": "add", "text": "ra"}]}
      ],
      "notApplicable": [{"verbId": "oir", "category": "imp.aff", "person": "1pl", "reasonPl": "Przykład"}]
    }
""".trimIndent()

/** Example sentences for two forms of the starter deck and nothing else. */
val EXAMPLES_PACK = """
    {
      "schemaVersion": 1, "packId": "examples-01", "titlePl": "Same przykłady", "locale": "es-ES", "source": "test",
      "verbs": [], "forms": [], "exercises": [],
      "examples": [
        {"id": "ex-01.1", "verbId": "conseguir", "formId": "conseguir.pret.1sg", "answer": "conseguí",
         "es": "Por fin conseguí una mesa.", "pl": "W końcu udało mi się zdobyć stolik.", "targetStart": 8, "targetEnd": 16},
        {"id": "ex-01.2", "verbId": "conseguir", "formId": "conseguir.pret.1sg", "answer": "conseguí",
         "es": "Conseguí dos entradas.", "pl": "Zdobyłem dwa bilety.", "targetStart": 0, "targetEnd": 8},
        {"id": "ex-01.3", "verbId": "salir", "formId": "salir.pret.1sg", "answer": "salí",
         "es": "Ayer salí del trabajo a las seis.", "pl": "Wczoraj wyszedłem z pracy o szóstej.",
         "targetStart": 5, "targetEnd": 9, "register": "colloquial", "whyPl": "Skończona czynność."}
      ]
    }
""".trimIndent()
