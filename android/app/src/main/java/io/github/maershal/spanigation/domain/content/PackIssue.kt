package io.github.maershal.spanigation.domain.content

/**
 * One reason why a pack was refused.
 *
 * [path] points into the JSON, e.g. `exercises[5].formIds[0]`, and is empty for the whole file.
 * [recordId] is the ID of the affected record, or of the pack when no single record is to blame.
 */
data class PackIssue(
    val code: IssueCode,
    val path: String,
    val recordId: String?,
    val messagePl: String,
) {
    /** One line of the copyable report. Contains pack content only, never learning history. */
    override fun toString(): String =
        listOfNotNull(path.ifEmpty { null }, recordId, messagePl, code.name).joinToString(" · ")
}

enum class IssueCode {
    // Reading
    READ_FAILED,
    TOO_LARGE,
    INVALID_ENCODING,
    INVALID_JSON,
    TRAILING_TEXT,
    DUPLICATE_FIELD,

    // Structure
    UNSUPPORTED_VERSION,
    UNSUPPORTED_LOCALE,
    UNKNOWN_FIELD,
    MISSING_FIELD,
    WRONG_TYPE,
    EMPTY_PACK,
    EMPTY_TEXT,
    TOO_LONG,
    INVALID_ID,
    INVALID_VALUE,
    UNKNOWN_CATEGORY,
    PERSON_NOT_ALLOWED,
    INVALID_ANSWER,
    INVALID_GAP,
    WRONG_COUNT,
    DUPLICATE_ITEM,

    // Consistency
    DUPLICATE_ID,
    ID_MISMATCH,
    DUPLICATE_ANSWER,
    MISSING_REFERENCE,
    MIXED_TARGETS,
    FORM_AND_EXCEPTION,
    UNKNOWN_BUILD_ANSWER,
    BUILD_INPUT_MISMATCH,
    BUILD_OUTPUT_MISMATCH,
    UNKNOWN_EXAMPLE_ANSWER,
    INVALID_TARGET_SPAN,
}

/** The step that refused the pack. Later steps are not run. */
enum class PackStage { READING, STRUCTURE, CONSISTENCY }

/** Nothing from a [Rejected] pack may be saved, not even its correct records. */
sealed interface PackResult<out T> {
    data class Accepted<T>(val value: T) : PackResult<T>

    /** [issues] is capped so a broken file cannot exhaust memory; [totalIssues] counts all of them. */
    data class Rejected(
        val stage: PackStage,
        val issues: List<PackIssue>,
        val totalIssues: Int = issues.size,
    ) : PackResult<Nothing>
}

class IssueCollector {
    private val kept = mutableListOf<PackIssue>()
    private var total = 0

    fun add(code: IssueCode, path: String, recordId: String?, messagePl: String) {
        total++
        if (kept.size < MAX_KEPT) kept += PackIssue(code, path, recordId, messagePl)
    }

    /** Null when nothing was reported. */
    fun rejection(stage: PackStage): PackResult.Rejected? =
        if (total == 0) null else PackResult.Rejected(stage, kept.toList(), total)

    private companion object {
        const val MAX_KEPT = 200
    }
}
