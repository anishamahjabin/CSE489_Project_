package com.campusconnect.app.util

import java.util.Locale

/**
 * Text search over a list that is already loaded (pure Kotlin, unit-tested).
 *
 * Firestore cannot search inside text, so the app reads a bounded window of recent documents
 * (with the filters Firestore can apply) and ranks them here. A production app would send the
 * query to a search service such as Algolia or Typesense instead.
 *
 * Rules:
 * - The query is split into words (letters, combining marks and digits, so Bengali words stay whole).
 * - Every word must match the title or the body (AND). A word matches a word of the text exactly,
 *   as its start ("lap" → "laptop"), or, for words of 3+ characters, inside it ("book" → "notebook").
 * - A match in the title counts more than one in the body, and a whole-word match more than a part.
 * - When the whole query appears in the title as written, the item gets a bonus.
 * - Equal scores keep the order of the input (the caller passes the newest or soonest first).
 */
object SearchEngine {

    /** Points per matched query word, by where and how it matched. */
    const val TITLE_WORD = 10
    const val TITLE_PREFIX = 6
    const val TITLE_INSIDE = 3
    const val BODY_WORD = 4
    const val BODY_PREFIX = 3
    const val BODY_INSIDE = 1
    const val PHRASE_BONUS = 8

    /** Query words shorter than this only match the start of a word ("a" must not match "bag"). */
    private const val MIN_INSIDE_LENGTH = 3
    /** Longer queries are cut, so one search cannot do unbounded work. */
    private const val MAX_TERMS = 8

    private val NON_WORD = Regex("""[^\p{L}\p{M}\p{N}]+""")

    /** One ranked item: its [score] and where the query words appear in its title. */
    data class Hit<T>(val item: T, val score: Int, val titleMatches: List<IntRange>)

    /** The distinct lower-case words of [query], at most [MAX_TERMS]. */
    fun terms(query: String): List<String> = words(query).distinct().take(MAX_TERMS)

    /**
     * The items that match every word of [query], best first. [title] and [body] give the text
     * to search; [body] may return several fields (description, place, category…).
     * With [byRelevance] false the matches keep the input order (e.g. a chosen price sort).
     * A blank query matches nothing.
     */
    fun <T> search(
        items: List<T>,
        query: String,
        title: (T) -> String,
        body: (T) -> List<String>,
        byRelevance: Boolean = true
    ): List<Hit<T>> {
        val terms = terms(query)
        if (terms.isEmpty()) return emptyList()
        val phrase = query.trim().lowercase(Locale.ROOT)
        val hits = items.mapNotNull { item ->
            val titleText = title(item)
            val score = score(terms, phrase, titleText, body(item).joinToString(" "))
            if (score == null) null else Hit(item, score, highlights(titleText, terms))
        }
        // sortedByDescending is stable, so equal scores keep the input order.
        return if (byRelevance) hits.sortedByDescending { it.score } else hits
    }

    /** The score of one item, or null if some query word is missing. */
    fun score(terms: List<String>, phrase: String, title: String, body: String): Int? {
        val titleWords = words(title)
        val bodyWords = words(body)
        var total = 0
        for (term in terms) {
            val inTitle = points(term, titleWords, TITLE_WORD, TITLE_PREFIX, TITLE_INSIDE)
            val inBody = points(term, bodyWords, BODY_WORD, BODY_PREFIX, BODY_INSIDE)
            val best = maxOf(inTitle, inBody)
            if (best == 0) return null
            total += best
        }
        if (terms.size > 1 && phrase.isNotEmpty() && title.lowercase(Locale.ROOT).contains(phrase)) {
            total += PHRASE_BONUS
        }
        return total
    }

    /**
     * Character ranges of [text] where a query word matches (for bold text in the results).
     * Ranges are sorted and never overlap. Empty when lower-casing changes the text's length
     * (rare letters such as "İ"), because the ranges would no longer line up.
     */
    fun highlights(text: String, terms: List<String>): List<IntRange> {
        val lower = text.lowercase(Locale.ROOT)
        if (lower.length != text.length || terms.isEmpty()) return emptyList()
        val ranges = mutableListOf<IntRange>()
        for (term in terms) {
            var from = 0
            while (true) {
                val at = lower.indexOf(term, from)
                if (at < 0) break
                val startsWord = at == 0 || !lower[at - 1].isWordChar()
                if (startsWord || term.length >= MIN_INSIDE_LENGTH) ranges += at until at + term.length
                from = at + 1
            }
        }
        return merge(ranges)
    }

    private fun points(term: String, words: List<String>, word: Int, prefix: Int, inside: Int): Int = when {
        words.any { it == term } -> word
        words.any { it.startsWith(term) } -> prefix
        term.length >= MIN_INSIDE_LENGTH && words.any { it.contains(term) } -> inside
        else -> 0
    }

    private fun words(text: String): List<String> =
        text.lowercase(Locale.ROOT).split(NON_WORD).filter { it.isNotEmpty() }

    private fun Char.isWordChar(): Boolean =
        isLetterOrDigit() || Character.getType(this).let {
            it == Character.NON_SPACING_MARK.toInt() || it == Character.COMBINING_SPACING_MARK.toInt() ||
                it == Character.ENCLOSING_MARK.toInt()
        }

    /** Sorts [ranges] and joins the ones that touch or overlap. */
    private fun merge(ranges: List<IntRange>): List<IntRange> {
        val merged = mutableListOf<IntRange>()
        for (range in ranges.sortedBy { it.first }) {
            val last = merged.lastOrNull()
            if (last != null && range.first <= last.last + 1) {
                merged[merged.lastIndex] = last.first..maxOf(last.last, range.last)
            } else {
                merged += range
            }
        }
        return merged
    }
}
