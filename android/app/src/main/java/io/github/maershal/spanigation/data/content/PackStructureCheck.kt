package io.github.maershal.spanigation.data.content

import io.github.maershal.spanigation.domain.content.ContentIds
import io.github.maershal.spanigation.domain.content.ExampleRegister
import io.github.maershal.spanigation.domain.content.Exercise
import io.github.maershal.spanigation.domain.content.FormSlot
import io.github.maershal.spanigation.domain.content.IssueCode
import io.github.maershal.spanigation.domain.content.IssueCode.DUPLICATE_ITEM
import io.github.maershal.spanigation.domain.content.IssueCode.EMPTY_PACK
import io.github.maershal.spanigation.domain.content.IssueCode.EMPTY_TEXT
import io.github.maershal.spanigation.domain.content.IssueCode.INVALID_ANSWER
import io.github.maershal.spanigation.domain.content.IssueCode.INVALID_GAP
import io.github.maershal.spanigation.domain.content.IssueCode.INVALID_ID
import io.github.maershal.spanigation.domain.content.IssueCode.INVALID_VALUE
import io.github.maershal.spanigation.domain.content.IssueCode.MISSING_FIELD
import io.github.maershal.spanigation.domain.content.IssueCode.PERSON_NOT_ALLOWED
import io.github.maershal.spanigation.domain.content.IssueCode.TOO_LONG
import io.github.maershal.spanigation.domain.content.IssueCode.UNKNOWN_CATEGORY
import io.github.maershal.spanigation.domain.content.IssueCode.UNKNOWN_FIELD
import io.github.maershal.spanigation.domain.content.IssueCode.UNSUPPORTED_LOCALE
import io.github.maershal.spanigation.domain.content.IssueCode.UNSUPPORTED_VERSION
import io.github.maershal.spanigation.domain.content.IssueCode.WRONG_COUNT
import io.github.maershal.spanigation.domain.content.IssueCode.WRONG_TYPE
import io.github.maershal.spanigation.domain.content.IssueCollector
import io.github.maershal.spanigation.domain.content.Level
import io.github.maershal.spanigation.domain.content.MAX_ANSWER_LENGTH
import io.github.maershal.spanigation.domain.content.Person
import io.github.maershal.spanigation.domain.content.Regularity
import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.content.isPatternSpace
import java.math.BigDecimal
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * The rules of docs/paczka-v1.schema.json written out by hand, with Polish messages.
 * A test compares the verdicts with the schema itself; change both together.
 */
internal class PackStructureCheck(private val root: JsonElement, private val issues: IssueCollector) {

    private val lists: Map<String, (JsonElement, JsonPath) -> Unit> = linkedMapOf(
        "verbs" to ::verb,
        "forms" to ::form,
        "exercises" to ::exercise,
        "notes" to ::note,
        "builds" to ::build,
        "notApplicable" to ::exception,
        "examples" to ::verbExample,
    )

    fun run() {
        val path = JsonPath.Root
        if (root !is JsonObject) {
            report(WRONG_TYPE, path, "Paczka musi być obiektem JSON.")
            return
        }
        // Another version may have different fields, so any further message would be misleading.
        root["schemaVersion"]?.let { if (!isSupportedVersion(it, path["schemaVersion"])) return }

        fields(root, path, PACK_FIELDS, lists.keys - PACK_FIELDS)
        root.on("packId", path) { value, at -> shortId(value, at) }
        root.on("titlePl", path) { value, at -> text(value, at) }
        root.on("locale", path) { value, at ->
            val locale = string(value, at)
            if (locale != null && locale != "es-ES") report(UNSUPPORTED_LOCALE, at, "Obsługiwany jest tylko język es-ES.")
        }
        root.on("source", path) { value, at -> text(value, at) }
        for ((name, check) in lists) {
            root.on(name, path) { value, at -> array(value, at)?.forEachIndexed { i, item -> check(item, at[i]) } }
        }
        if (lists.keys.all { name -> root[name].let { it == null || it is JsonArray && it.isEmpty() } }) {
            report(EMPTY_PACK, path, "Paczka nie zawiera żadnego wpisu.")
        }
    }

    private fun verb(value: JsonElement, path: JsonPath) {
        val verb = record(value, path, setOf("id", "lemma", "pl"), setOf("rank", "regularity", "pronominal")) ?: return
        verb.on("id", path) { it, at -> shortId(it, at) }
        verb.on("lemma", path) { it, at -> text(it, at) }
        verb.on("pl", path) { it, at -> text(it, at) }
        verb.on("rank", path) { it, at ->
            val rank = integer(it, at)
            if (rank != null && (rank < BigDecimal.ONE || rank > MAX_RANK)) {
                report(INVALID_VALUE, at, "Pozycja w rankingu musi być liczbą od 1 do $MAX_RANK.")
            }
        }
        verb.on("regularity", path) { it, at -> oneOf(it, at, Regularity.entries.map(Regularity::code)) }
        verb.on("pronominal", path) { it, at ->
            if (it !is JsonPrimitive || it.isString || it.content !in setOf("true", "false")) {
                report(WRONG_TYPE, at, "Oczekiwano wartości true lub false.")
            }
        }
    }

    private fun form(value: JsonElement, path: JsonPath) {
        val form = record(value, path, setOf("id", "verbId", "category", "person", "answers")) ?: return
        form.on("id", path) { it, at -> formId(it, at) }
        slot(form, path)
        form.on("answers", path) { it, at ->
            list(it, at, 1..Int.MAX_VALUE, distinct = true) { answer, answerPath -> answer(answer, answerPath) }
        }
    }

    private fun exercise(value: JsonElement, path: JsonPath) {
        val exercise = record(value, path, setOf("id", "level", "topic", "formIds", "es", "pl", "whyPl")) ?: return
        exercise.on("id", path) { it, at -> dottedId(it, at) }
        exercise.on("level", path) { it, at -> oneOf(it, at, Level.entries.map(Level::name)) }
        exercise.on("topic", path) { it, at -> text(it, at) }
        exercise.on("formIds", path) { it, at ->
            list(it, at, 1..MAX_FORM_IDS, distinct = true) { formId, formIdPath -> formId(formId, formIdPath) }
        }
        exercise.on("es", path) { it, at -> sentenceWithGap(it, at) }
        exercise.on("pl", path) { it, at -> text(it, at) }
        exercise.on("whyPl", path) { it, at -> text(it, at) }
    }

    private fun note(value: JsonElement, path: JsonPath) {
        val texts = setOf("meaningPl", "cuesPl", "pitfallPl", "contrastPl")
        val note = record(value, path, texts + setOf("category", "examples")) ?: return
        note.on("category", path) { it, at -> category(it, at) }
        for (name in texts) note.on(name, path) { it, at -> text(it, at) }
        note.on("examples", path) { it, at ->
            list(it, at, 2..Int.MAX_VALUE, distinct = true) { example, examplePath -> example(example, examplePath) }
        }
    }

    private fun example(value: JsonElement, path: JsonPath) {
        val example = record(value, path, setOf("es", "pl", "whyPl")) ?: return
        example.on("es", path) { it, at -> wholeSentence(it, at) }
        example.on("pl", path) { it, at -> text(it, at) }
        example.on("whyPl", path) { it, at -> text(it, at) }
    }

    private fun build(value: JsonElement, path: JsonPath) {
        val build = record(value, path, setOf("formId", "answer", "rulePl", "blocks")) ?: return
        build.on("formId", path) { it, at -> formId(it, at) }
        build.on("answer", path) { it, at -> answer(it, at) }
        build.on("rulePl", path) { it, at -> text(it, at) }
        build.on("blocks", path) { it, at ->
            list(it, at, 1..Int.MAX_VALUE, distinct = false) { block, blockPath -> block(block, blockPath) }
        }
    }

    private fun block(value: JsonElement, path: JsonPath) {
        if (value !is JsonObject) {
            report(WRONG_TYPE, path, "Oczekiwano obiektu.")
            return
        }
        val op = value["op"]
        if (op == null) {
            report(MISSING_FIELD, path["op"], "Brak wymaganego pola op.")
            return
        }
        val parts = when (oneOf(op, path["op"], listOf("keep", "remove", "add", "replace"))) {
            null -> return
            "replace" -> setOf("from", "to")
            else -> setOf("text")
        }
        fields(value, path, parts + "op")
        for (name in parts) value.on(name, path) { it, at -> fragment(it, at) }
    }

    private fun exception(value: JsonElement, path: JsonPath) {
        val exception = record(value, path, setOf("verbId", "category", "person", "reasonPl")) ?: return
        slot(exception, path)
        exception.on("reasonPl", path) { it, at -> text(it, at) }
    }

    private fun verbExample(value: JsonElement, path: JsonPath) {
        val required = setOf("id", "verbId", "formId", "answer", "es", "pl", "targetStart", "targetEnd")
        val example = record(value, path, required, setOf("register", "whyPl")) ?: return
        example.on("id", path) { it, at -> dottedId(it, at) }
        example.on("verbId", path) { it, at -> shortId(it, at) }
        example.on("formId", path) { it, at -> formId(it, at) }
        example.on("answer", path) { it, at -> answer(it, at) }
        example.on("es", path) { it, at -> wholeSentence(it, at) }
        example.on("pl", path) { it, at -> text(it, at) }
        example.on("targetStart", path) { it, at -> place(it, at, least = 0) }
        example.on("targetEnd", path) { it, at -> place(it, at, least = 1) }
        example.on("register", path) { it, at -> oneOf(it, at, ExampleRegister.entries.map(ExampleRegister::code)) }
        example.on("whyPl", path) { it, at -> text(it, at) }
    }

    /** A place in a sentence. Whether the form really stands there is checked together with the form. */
    private fun place(value: JsonElement, path: JsonPath, least: Int) {
        val place = integer(value, path) ?: return
        if (place < BigDecimal(least) || place > BigDecimal(MAX_TEXT)) {
            report(INVALID_VALUE, path, "Miejsce w zdaniu musi być liczbą od $least do $MAX_TEXT.")
        }
    }

    private fun slot(record: JsonObject, path: JsonPath) {
        record.on("verbId", path) { it, at -> shortId(it, at) }
        val category = record["category"]?.let { category(it, path["category"]) }
        val person = record["person"]
            ?.let { oneOf(it, path["person"], Person.entries.map(Person::code)) }
            ?.let(Person::fromCode)
        if (category != null && person != null && person !in category.persons) {
            report(
                PERSON_NOT_ALLOWED, path["person"],
                "Kategoria ${category.code} nie dopuszcza osoby ${person.code}. " +
                    "Dozwolone: ${category.persons.joinToString { it.code }}.",
            )
        }
    }

    private fun isSupportedVersion(value: JsonElement, path: JsonPath): Boolean {
        val version = integer(value, path) ?: return false
        if (version.compareTo(BigDecimal.ONE) == 0) return true
        report(
            UNSUPPORTED_VERSION, path,
            "Ta aplikacja czyta tylko format w wersji 1. Sprawdź, czy jest jej aktualizacja.",
        )
        return false
    }

    private fun category(value: JsonElement, path: JsonPath): VerbCategory? {
        val code = string(value, path) ?: return null
        val category = VerbCategory.fromCode(code)
        if (category == null) {
            report(
                UNKNOWN_CATEGORY, path,
                "Nieznana kategoria „${code.shortened()}”. Sprawdź kod lub zaktualizuj aplikację.",
            )
        }
        return category
    }

    private fun shortId(value: JsonElement, path: JsonPath) =
        id(value, path, ContentIds.MAX_SHORT_ID, ID_CHARACTERS, ContentIds::isShortId)

    private fun dottedId(value: JsonElement, path: JsonPath) =
        id(value, path, ContentIds.MAX_LONG_ID, "$ID_CHARACTERS, części oddzielone kropką", ContentIds::isExerciseId)

    private fun formId(value: JsonElement, path: JsonPath) =
        id(value, path, ContentIds.MAX_LONG_ID, "hasło.kategoria.osoba, np. tener.pres.2pl") {
            FormSlot.parse(it) != null
        }

    private fun id(value: JsonElement, path: JsonPath, max: Int, shapePl: String, isValid: (String) -> Boolean) {
        val id = string(value, path) ?: return
        if (!isValid(id)) {
            report(INVALID_ID, path, "Nieprawidłowe ID „${id.shortened()}”. Wymagane: $shapePl, najwyżej $max znaków.")
        }
    }

    private fun answer(value: JsonElement, path: JsonPath) {
        val answer = string(value, path) ?: return
        if (answer.isEmpty()) {
            report(EMPTY_TEXT, path, "Odpowiedź nie może być pusta.")
            return
        }
        maxLength(answer, path, MAX_ANSWER_LENGTH)
        val isClean = answer.split(' ').all { word ->
            word.isNotEmpty() && word.none { it == '_' || it.isPatternSpace() }
        }
        if (!isClean) {
            report(INVALID_ANSWER, path, "Dozwolone są tylko pojedyncze spacje między słowami, bez znaków _.")
        }
    }

    private fun wholeSentence(value: JsonElement, path: JsonPath) {
        if (text(value, path)?.contains('_') == true) {
            report(INVALID_GAP, path, "Przykład musi być pełnym zdaniem, bez luki i znaku _.")
        }
    }

    private fun sentenceWithGap(value: JsonElement, path: JsonPath) {
        val sentence = string(value, path) ?: return
        maxLength(sentence, path, MAX_TEXT)
        if (Exercise.GAP !in sentence || sentence.count { it == '_' } != Exercise.GAP.length) {
            report(INVALID_GAP, path, "Zdanie musi mieć dokładnie jedną lukę ___ i żadnych innych znaków _.")
        } else if (sentence.all { it == '_' || it.isPatternSpace() }) {
            report(EMPTY_TEXT, path, "Zdanie nie może składać się z samej luki.")
        }
    }

    private fun fragment(value: JsonElement, path: JsonPath) {
        val fragment = string(value, path) ?: return
        if (fragment.isEmpty()) report(EMPTY_TEXT, path, "Fragment nie może być pusty.")
        maxLength(fragment, path, MAX_FRAGMENT)
    }

    private fun text(value: JsonElement, path: JsonPath): String? {
        val text = string(value, path) ?: return null
        if (text.all { it.isPatternSpace() }) report(EMPTY_TEXT, path, "Tekst nie może być pusty.")
        maxLength(text, path, MAX_TEXT)
        return text
    }

    /** JSON Schema counts code points, not UTF-16 units. */
    private fun maxLength(text: String, path: JsonPath, max: Int) {
        if (text.codePointCount(0, text.length) > max) report(TOO_LONG, path, "Dozwolone najwyżej $max znaków.")
    }

    private fun oneOf(value: JsonElement, path: JsonPath, allowed: List<String>): String? {
        val text = string(value, path) ?: return null
        if (text in allowed) return text
        report(INVALID_VALUE, path, "Niedozwolona wartość „${text.shortened()}”. Dozwolone: ${allowed.joinToString()}.")
        return null
    }

    private fun string(value: JsonElement, path: JsonPath): String? {
        if (value is JsonPrimitive && value.isString) return value.content
        report(WRONG_TYPE, path, "Oczekiwano tekstu.")
        return null
    }

    private fun integer(value: JsonElement, path: JsonPath): BigDecimal? {
        val literal = (value as? JsonPrimitive)?.takeUnless { it.isString || it is JsonNull }?.content
        // The length limit keeps absurdly long literals from being converted.
        val number = literal?.takeIf { it.length <= 64 }?.toBigDecimalOrNull()
        if (number != null && (number.signum() == 0 || number.stripTrailingZeros().scale() <= 0)) return number
        report(WRONG_TYPE, path, "Oczekiwano liczby całkowitej.")
        return null
    }

    private fun array(value: JsonElement, path: JsonPath): JsonArray? {
        if (value is JsonArray) return value
        report(WRONG_TYPE, path, "Oczekiwano listy.")
        return null
    }

    private fun list(
        value: JsonElement,
        path: JsonPath,
        size: IntRange,
        distinct: Boolean,
        check: (JsonElement, JsonPath) -> Unit,
    ) {
        val items = array(value, path) ?: return
        if (items.size < size.first) {
            report(WRONG_COUNT, path, "Liczba elementów: ${items.size}. Wymagane co najmniej: ${size.first}.")
        } else if (items.size > size.last) {
            report(WRONG_COUNT, path, "Liczba elementów: ${items.size}. Dozwolone najwyżej: ${size.last}.")
        }
        val seen = HashSet<JsonElement>()
        items.forEachIndexed { i, item ->
            if (distinct && !seen.add(item)) report(DUPLICATE_ITEM, path[i], "Powtórzony element listy.")
            check(item, path[i])
        }
    }

    private fun record(
        value: JsonElement,
        path: JsonPath,
        required: Set<String>,
        optional: Set<String> = emptySet(),
    ): JsonObject? {
        if (value !is JsonObject) {
            report(WRONG_TYPE, path, "Oczekiwano obiektu.")
            return null
        }
        fields(value, path, required, optional)
        return value
    }

    private fun fields(
        value: JsonObject,
        path: JsonPath,
        required: Set<String>,
        optional: Set<String> = emptySet(),
    ) {
        for (name in required) {
            if (name !in value) report(MISSING_FIELD, path[name], "Brak wymaganego pola $name.")
        }
        for (name in value.keys) {
            if (name !in required && name !in optional) {
                report(UNKNOWN_FIELD, path[name], "Nieznane pole „${name.shortened()}”.")
            }
        }
    }

    private inline fun JsonObject.on(name: String, path: JsonPath, check: (JsonElement, JsonPath) -> Unit) {
        this[name]?.let { check(it, path[name]) }
    }

    private fun report(code: IssueCode, path: JsonPath, messagePl: String) {
        issues.add(code, path.toString(), recordId(root, path), messagePl)
    }

    private companion object {
        const val MAX_TEXT = 4000
        const val MAX_FRAGMENT = 120
        const val MAX_FORM_IDS = 20
        const val ID_CHARACTERS = "małe litery bez akcentów, cyfry, - i _"
        val MAX_RANK: BigDecimal = BigDecimal(Int.MAX_VALUE)
        val PACK_FIELDS =
            setOf("schemaVersion", "packId", "titlePl", "locale", "source", "verbs", "forms", "exercises")
    }
}

/** Finds the ID of the record that contains [path], falling back to the pack ID. */
internal fun recordId(root: JsonElement, path: JsonPath): String? {
    val pack = root as? JsonObject ?: return null
    val list = path.segments.getOrNull(0) as? String
    val index = path.segments.getOrNull(1) as? Int
    val record = if (index == null) null else (pack[list] as? JsonArray)?.getOrNull(index) as? JsonObject
    val id = when {
        record == null -> null
        list == "notes" -> record.text("category")
        list == "builds" -> record.text("formId")
        list == "notApplicable" ->
            listOfNotNull(record.text("verbId"), record.text("category")?.removePrefix("ind."), record.text("person"))
                .joinToString(".")
                .ifEmpty { null }
        else -> record.text("id")
    }
    return (id ?: pack.text("packId"))?.shortened()
}

private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content
