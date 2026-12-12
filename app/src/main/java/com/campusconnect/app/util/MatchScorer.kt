package com.campusconnect.app.util

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Suggests which "found" posts might be a "lost" item (and the other way round).
 * Pure Kotlin, unit-tested in MatchScorerTest.
 *
 * Score out of 100:
 * - same category: 40 (the strongest signal: a wallet is never a phone);
 * - same campus location: 20;
 * - dates within 7 days: up to 20 (more the closer they are);
 * - shared words in title and description: up to 20.
 */
object MatchScorer {

    const val CATEGORY_POINTS = 40
    const val LOCATION_POINTS = 20
    const val DATE_POINTS = 20
    const val KEYWORD_POINTS = 20
    const val DATE_WINDOW_DAYS = 7

    /**
     * Suggestions below this score are not shown. Above [CATEGORY_POINTS] on purpose: the same
     * category alone (every wallet) is not a match; it needs a place, a close date or shared words too.
     */
    const val MIN_SCORE = 45
    const val DEFAULT_LIMIT = 3

    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** How good a match is, shown as a label on the suggestion. */
    enum class Level { STRONG, GOOD, POSSIBLE }

    /** The parts of a post that matching looks at. */
    data class Candidate(
        val id: String,
        val ownerUid: String,
        val type: String,
        val category: String,
        val locationName: String,
        val eventDateMillis: Long?,
        val text: String
    )

    data class Match<T>(val item: T, val score: Int, val level: Level)

    fun levelFor(score: Int): Level = when {
        score >= 70 -> Level.STRONG
        score >= 50 -> Level.GOOD
        else -> Level.POSSIBLE
    }

    fun score(a: Candidate, b: Candidate): Int {
        var score = 0
        if (a.category.isNotEmpty() && a.category.equals(b.category, ignoreCase = true)) score += CATEGORY_POINTS
        if (a.locationName.isNotEmpty() && a.locationName.equals(b.locationName, ignoreCase = true)) score += LOCATION_POINTS
        score += datePoints(a.eventDateMillis, b.eventDateMillis)
        score += keywordPoints(a.text, b.text)
        return score
    }

    /**
     * The best [limit] matches for [target] among [items]: only the opposite type, never the
     * same post or the same owner, at least [MIN_SCORE], best first.
     */
    fun <T> topMatches(
        target: Candidate,
        items: List<T>,
        limit: Int = DEFAULT_LIMIT,
        toCandidate: (T) -> Candidate
    ): List<Match<T>> = items
        .map { it to toCandidate(it) }
        .filter { (_, c) -> c.type != target.type && c.id != target.id && c.ownerUid != target.ownerUid }
        .map { (item, c) -> score(target, c).let { Match(item, it, levelFor(it)) } }
        .filter { it.score >= MIN_SCORE }
        .sortedByDescending { it.score }
        .take(limit)

    /** Up to [DATE_POINTS] when the dates are at most [DATE_WINDOW_DAYS] apart, 0 otherwise. */
    fun datePoints(aMillis: Long?, bMillis: Long?): Int {
        if (aMillis == null || bMillis == null) return 0
        val days = abs(aMillis - bMillis) / DAY_MS
        if (days > DATE_WINDOW_DAYS) return 0
        return (DATE_POINTS * (DATE_WINDOW_DAYS + 1 - days) / (DATE_WINDOW_DAYS + 1)).toInt()
    }

    /** Up to [KEYWORD_POINTS] for shared words (Jaccard similarity, doubled, capped). */
    fun keywordPoints(aText: String, bText: String): Int {
        val a = keywords(aText)
        val b = keywords(bText)
        if (a.isEmpty() || b.isEmpty()) return 0
        val shared = a.intersect(b).size
        if (shared == 0) return 0
        val jaccard = shared.toDouble() / a.union(b).size
        return (jaccard * 2 * KEYWORD_POINTS).roundToInt().coerceAtMost(KEYWORD_POINTS)
    }

    /**
     * Lower-case words of 3+ letters/digits, without common filler words. Combining marks
     * (\p{M}) count as letters so Bengali words such as "নীল" are not split at vowel signs.
     */
    fun keywords(text: String): Set<String> =
        text.lowercase(Locale.ROOT)
            .split(NON_WORD)
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .toSet()

    private val NON_WORD = Regex("""[^\p{L}\p{M}\p{N}]+""")

    private val STOP_WORDS = setOf(
        "the", "and", "for", "with", "near", "found", "lost", "this", "that", "has", "have", "was",
        "were", "from", "are", "but", "not", "you", "your", "its", "it's", "our", "his", "her",
        "please", "contact", "someone", "around", "today", "yesterday", "left", "item"
    )
}
