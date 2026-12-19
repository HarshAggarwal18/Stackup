package io.github.harshaggarwal18.stackup.data.repo

import java.text.Normalizer

/** Turns what the person typed into a safe FTS4 prefix query: every word must match the start of some token. */
object SearchQuery {
    private val marks = Regex("\\p{M}+")
    private val nonWord = Regex("[^\\p{L}\\p{N}]+")

    fun fold(text: String): String = marks.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase()

    fun tokens(text: String): List<String> = fold(text).split(nonWord).filter { it.isNotEmpty() }.take(8)

    /** null when there is nothing to search for. */
    fun fts(text: String): String? = tokens(text).takeIf { it.isNotEmpty() }?.joinToString(" ") { "$it*" }
}
