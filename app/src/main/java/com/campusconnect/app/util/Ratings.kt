package com.campusconnect.app.util

import java.util.Locale
import kotlin.math.roundToInt

/** Star-rating maths, kept pure for unit tests (RatingsTest). */
object Ratings {
    const val MIN_STARS = 1
    const val MAX_STARS = 5

    fun isValidStars(stars: Int): Boolean = stars in MIN_STARS..MAX_STARS

    /** Average stars, or 0.0 when there are no ratings. */
    fun average(sum: Long, count: Long): Double = if (count <= 0) 0.0 else sum.toDouble() / count

    /** The average rounded to the nearest half star, for a 5-star bar. */
    fun starsForBar(average: Double): Float = ((average * 2).roundToInt() / 2.0).toFloat()

    /** One decimal, in the user's number format (e.g. "4.5", or "4,5" in some languages). */
    fun formatAverage(average: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.1f", average)
}
