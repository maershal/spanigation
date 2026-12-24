package io.github.maershal.spanigation.db

import io.github.maershal.spanigation.domain.content.VerbCategory
import io.github.maershal.spanigation.domain.library.BookPage
import io.github.maershal.spanigation.domain.library.LibraryRepository
import java.util.concurrent.CopyOnWriteArrayList

/** Remembers which pages of the book have been read, in order. */
class CountingLibrary(private val library: LibraryRepository) : LibraryRepository by library {
    val pages = CopyOnWriteArrayList<VerbCategory>()

    override suspend fun bookPage(verbId: String, category: VerbCategory): BookPage? {
        pages += category
        return library.bookPage(verbId, category)
    }
}
