package com.campusconnect.app.util

import com.campusconnect.app.util.MatchScorer.Candidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchScorerTest {

    private val day = 24L * 60 * 60 * 1000
    private val today = 1_765_000_000_000L

    private fun candidate(
        id: String, type: String, category: String = "Wallet", location: String = "Library",
        date: Long? = today, text: String = "black leather wallet", owner: String = "owner-$id"
    ) = Candidate(id, owner, type, category, location, date, text)

    private val lostWallet = candidate("lost", "lost", text = "Black leather wallet with student card inside")

    @Test fun sameEverything_isStrongMatch() {
        val found = candidate("found", "found", text = "Found black leather wallet, student card inside")
        val score = MatchScorer.score(lostWallet, found)
        assertTrue("score $score", score >= 70)
        assertEquals(MatchScorer.Level.STRONG, MatchScorer.levelFor(score))
    }

    @Test fun categoryAlone_isBelowMinimum() {
        val found = candidate("found", "found", location = "Cafeteria", date = today - 30 * day, text = "brown purse")
        assertEquals(MatchScorer.CATEGORY_POINTS, MatchScorer.score(lostWallet, found))
        assertTrue(MatchScorer.CATEGORY_POINTS < MatchScorer.MIN_SCORE)
    }

    @Test fun categoryAndLocation_isGoodMatch() {
        val found = candidate("found", "found", date = null, text = "brown purse")
        val score = MatchScorer.score(lostWallet, found)
        assertEquals(60, score)
        assertEquals(MatchScorer.Level.GOOD, MatchScorer.levelFor(score))
    }

    @Test fun categoryCompare_ignoresCase() {
        val found = candidate("found", "found", category = "wallet", location = "", date = null, text = "")
        assertEquals(MatchScorer.CATEGORY_POINTS, MatchScorer.score(lostWallet, found))
    }

    @Test fun datePoints_fallOffOverSevenDays() {
        assertEquals(20, MatchScorer.datePoints(today, today))
        assertEquals(17, MatchScorer.datePoints(today, today - day))
        assertEquals(2, MatchScorer.datePoints(today, today + 7 * day))
        assertEquals(0, MatchScorer.datePoints(today, today - 8 * day))
        assertEquals(0, MatchScorer.datePoints(null, today))
    }

    @Test fun keywordPoints() {
        assertEquals(0, MatchScorer.keywordPoints("red umbrella", "blue phone"))
        assertEquals(MatchScorer.KEYWORD_POINTS, MatchScorer.keywordPoints("blue phone case", "Blue phone case!"))
        assertEquals(0, MatchScorer.keywordPoints("", "blue phone"))
        // 1 shared word out of 3 different: jaccard 1/3, doubled = 2/3 of 20 points.
        assertEquals(13, MatchScorer.keywordPoints("blue phone", "phone charger"))
    }

    @Test fun keywords_dropShortAndFillerWords() {
        assertEquals(setOf("wallet", "library"), MatchScorer.keywords("Lost the wallet in my library!!"))
    }

    @Test fun keywords_keepBengaliWordsWhole() {
        // Vowel signs (ী, া) and the virama (্) are combining marks, not letters.
        assertEquals(setOf("500", "নীল", "ব্যাগ"), MatchScorer.keywords("৳500 নীল ব্যাগ"))
    }

    @Test fun topMatches_onlyOppositeTypeOtherOwnerBestFirst() {
        val strong = candidate("f1", "found", text = "black leather wallet student card")
        val weaker = candidate("f2", "found", location = "Cafeteria", text = "black wallet")
        val sameType = candidate("l2", "lost")
        val sameOwner = candidate("f3", "found", owner = lostWallet.ownerUid)
        val unrelated = candidate("f4", "found", category = "Phone", location = "Main Gate", date = null, text = "phone")

        val matches = MatchScorer.topMatches(lostWallet, listOf(weaker, sameType, unrelated, sameOwner, strong)) { it }

        assertEquals(listOf("f1", "f2"), matches.map { it.item.id })
        assertTrue(matches[0].score >= matches[1].score)
    }

    @Test fun topMatches_keepsAtMostThree() {
        val items = (1..5).map { candidate("f$it", "found") }
        assertEquals(3, MatchScorer.topMatches(lostWallet, items) { it }.size)
    }

    @Test fun levels() {
        assertEquals(MatchScorer.Level.STRONG, MatchScorer.levelFor(70))
        assertEquals(MatchScorer.Level.GOOD, MatchScorer.levelFor(69))
        assertEquals(MatchScorer.Level.GOOD, MatchScorer.levelFor(50))
        assertEquals(MatchScorer.Level.POSSIBLE, MatchScorer.levelFor(49))
    }
}
