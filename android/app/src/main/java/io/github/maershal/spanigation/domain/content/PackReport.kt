package io.github.maershal.spanigation.domain.content

/** Longer than any correct path or ID, but an unknown field can have a name as long as the pack itself. */
private const val MAX_PART = 200

private val controlCharacters = Regex("\\p{Cntrl}+")

private fun shorten(text: String): String {
    val line = text.take(MAX_PART).replace(controlCharacters, " ")
    return if (text.length > MAX_PART) "$line…" else line
}

/** Safe to show and copy whatever the pack contains. */
fun PackIssue.shortened(): PackIssue =
    copy(path = shorten(path), recordId = recordId?.let(::shorten), messagePl = shorten(messagePl))

val PackStage.namePl: String
    get() = when (this) {
        PackStage.READING -> "odczyt"
        PackStage.STRUCTURE -> "struktura"
        PackStage.CONSISTENCY -> "spójność"
    }

/** A plain text to copy for whoever prepared the pack. Contains nothing about the user or their learning. */
fun PackResult.Rejected.reportPl(): String = buildString {
    appendLine("Paczka odrzucona. Etap: ${stage.namePl}. Usterki: $totalIssues.")
    issues.forEach { appendLine(it.shortened()) }
    if (totalIssues > issues.size) appendLine("Dalsze usterki, bez opisu: ${totalIssues - issues.size}.")
}.trimEnd()
