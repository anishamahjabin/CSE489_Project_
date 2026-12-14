package com.campusconnect.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {

    private data class Doc(val title: String, val body: String = "")

    private fun search(query: String, vararg docs: Doc, byRelevance: Boolean = true) =
        SearchEngine.search(docs.toList(), query, title = { it.title }, body = { listOf(it.body) }, byRelevance = byRelevance)
            .map { it.item.title }

    @Test fun blankQuery_matchesNothing() {
        assertEquals(emptyList<String>(), search("   ", Doc("Desk lamp")))
    }

    @Test fun everyWordMustMatch() {
        val docs = arrayOf(Doc("Desk lamp", "white, USB"), Doc("Floor lamp", "black"))
        assertEquals(listOf("Desk lamp"), search("lamp white", *docs))
        assertEquals(emptyList<String>(), search("lamp green", *docs))
    }

    @Test fun matchingIgnoresCaseAndPunctuation() {
        assertEquals(listOf("Blue WALLET (leather)"), search("wallet, LEATHER!", Doc("Blue WALLET (leather)")))
    }

    @Test fun titleMatchesRankAboveBodyMatches() {
        val result = search("calculator", Doc("Bag", "has a calculator inside"), Doc("Casio calculator"))
        assertEquals(listOf("Casio calculator", "Bag"), result)
    }

    @Test fun wholeWordRanksAbovePrefixAndPrefixAboveInside() {
        val result = search("book", Doc("Notebook"), Doc("Bookshelf"), Doc("Book"))
        assertEquals(listOf("Book", "Bookshelf", "Notebook"), result)
    }

    @Test fun shortWordsMatchOnlyTheStartOfAWord() {
        assertEquals(listOf("Pen drive"), search("pe", Doc("Pen drive"), Doc("Laptop")))
        // "ap" is inside "laptop" but too short to match inside a word.
        assertEquals(emptyList<String>(), search("ap", Doc("Laptop")))
    }

    @Test fun wholePhraseInTitleGetsABonus() {
        val terms = SearchEngine.terms("desk lamp")
        val phrase = SearchEngine.score(terms, "desk lamp", "Desk lamp for sale", "")!!
        val apart = SearchEngine.score(terms, "desk lamp", "Lamp for a desk", "")!!
        assertEquals(SearchEngine.PHRASE_BONUS, phrase - apart)
    }

    @Test fun missingWordGivesNoScore() {
        assertNull(SearchEngine.score(listOf("lamp", "red"), "lamp red", "Desk lamp", "white"))
    }

    @Test fun equalScoresKeepTheInputOrder() {
        val result = search("lamp", Doc("Lamp A"), Doc("Lamp B"), Doc("Lamp C"))
        assertEquals(listOf("Lamp A", "Lamp B", "Lamp C"), result)
    }

    @Test fun withoutRelevanceTheInputOrderIsKept() {
        val result = search("book", Doc("Notebook"), Doc("Book"), byRelevance = false)
        assertEquals(listOf("Notebook", "Book"), result)
    }

    @Test fun bengaliWordsMatchWhole() {
        // Vowel signs are combining marks; they must not split the word.
        assertEquals(listOf("নীল ব্যাগ"), search("ব্যাগ", Doc("নীল ব্যাগ"), Doc("কালো ছাতা")))
    }

    @Test fun termsAreDistinctAndLimited() {
        assertEquals(listOf("lamp", "desk"), SearchEngine.terms("Lamp lamp DESK"))
        assertEquals(8, SearchEngine.terms("a b c d e f g h i j").size)
    }

    @Test fun highlightsCoverMatchedWords_mergedAndSorted() {
        val text = "Desk lamp, desk"
        val ranges = SearchEngine.highlights(text, listOf("desk", "lamp"))
        assertEquals(listOf(0..3, 5..8, 11..14), ranges)
        assertEquals("lamp", text.substring(ranges[1]))
    }

    @Test fun highlightsSkipShortTermsInsideWords() {
        assertEquals(emptyList<IntRange>(), SearchEngine.highlights("Laptop", listOf("ap")))
        assertEquals(listOf(2..5), SearchEngine.highlights("Notebook", listOf("tebo")))
    }

    @Test fun hitsCarryTitleHighlights() {
        val hit = SearchEngine.search(listOf("Blue umbrella"), "umbrella", { it }, { emptyList() }).single()
        assertTrue(hit.score > 0)
        assertEquals(listOf(5..12), hit.titleMatches)
    }
}
