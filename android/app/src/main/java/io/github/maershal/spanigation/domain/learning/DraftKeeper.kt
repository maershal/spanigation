package io.github.maershal.spanigation.domain.learning

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A typed text that the database has not confirmed yet. [failed] means that the last attempt to store it broke. */
data class UnsavedDraft(val question: OccurrenceKey, val draft: Draft, val failed: Boolean = false)

/**
 * Stores typed text, one write at a time and always the newest version. It lives as long as the app, because
 * a screen opened again right after leaving has to see the text whose write is still on its way.
 *
 * One slot is enough: only the question on screen takes text. Nothing here may ever be logged.
 *
 * [store] is [SessionRepository.saveDraft].
 */
class DraftKeeper(
    private val store: suspend (OccurrenceKey, Draft) -> Boolean,
    private val scope: CoroutineScope,
) {
    private val mutableUnsaved = MutableStateFlow<UnsavedDraft?>(null)
    private val writing = Mutex()

    /** What was typed but is not known to be stored; null when everything is settled. */
    val unsaved: StateFlow<UnsavedDraft?> = mutableUnsaved.asStateFlow()

    /** Takes over a new text and starts storing it. [draft] needs a higher version than the one before. */
    fun edit(question: OccurrenceKey, draft: Draft) {
        // A failure stays visible until a write succeeds, not only until the next keystroke.
        mutableUnsaved.update { old ->
            UnsavedDraft(question, draft, failed = old?.question == question && old.failed)
        }
        scope.launch { write() }
    }

    /**
     * Waits until the newest text is settled, trying again after an earlier failure. Returns false only when
     * the write broke; the text then stays in [unsaved]. The write goes on even if the caller is cancelled.
     */
    suspend fun save(): Boolean = scope.async { write() }.await()

    /** Tries once more to store the text of [question], and of no other one. */
    fun retry(question: OccurrenceKey) {
        if (unsaved.value?.question == question) scope.launch { write() }
    }

    /** Forgets the text of every question except [question]. */
    fun forgetOthers(question: OccurrenceKey?) = mutableUnsaved.update { it?.takeIf { it.question == question } }

    private suspend fun write(): Boolean = writing.withLock {
        while (true) {
            val (question, draft) = unsaved.value ?: break
            try {
                // False is a proper answer, not a failure: the question takes no more text or has a newer one.
                store(question, draft)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutableUnsaved.update { if (it?.question == question) it.copy(failed = true) else it }
                return@withLock false
            }
            mutableUnsaved.update { if (it?.question == question && it.draft == draft) null else it }
        }
        true
    }
}
