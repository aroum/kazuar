// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ContextPredictionsTest {
    private fun context(vararg words: String) =
        NgramContext(*words.reversed().map { NgramContext.WordInfo(it) }.toTypedArray())

    @Test fun earlierWordChangesPredictionForTheSameLastWord() {
        assertEquals("you", ContextPredictions.forContext(Locale.US, context("How", "are")).first())
        assertEquals("here", ContextPredictions.forContext(Locale.US, context("we", "are")).first())
        val russian = Locale.forLanguageTag("ru")
        assertEquals("знаю", ContextPredictions.forContext(russian, context("я", "не")).first())
        assertEquals("знаем", ContextPredictions.forContext(russian, context("мы", "не")).first())
    }

    @Test fun missingOrSentenceSeparatedContextUsesDictionaryFallback() {
        assertTrue(ContextPredictions.forContext(Locale.US, context("are")).isEmpty())
        val separated = NgramContext(NgramContext.WordInfo("are"),
            NgramContext.WordInfo.BEGINNING_OF_SENTENCE_WORD_INFO, NgramContext.WordInfo("how"))
        assertTrue(ContextPredictions.forContext(Locale.US, separated).isEmpty())
        assertTrue(ContextPredictions.forContext(Locale.FRANCE, context("how", "are")).isEmpty())
    }
    @Test fun predictionCachePreservesContextPositionsAndSentenceBoundaries() {
        val adjacent = context("how", "are")
        val withGap = NgramContext(NgramContext.WordInfo("are"),
            NgramContext.WordInfo.EMPTY_WORD_INFO, NgramContext.WordInfo("how"))
        assertNotEquals(adjacent.predictionCacheKey(), withGap.predictionCacheKey())
        assertNotEquals(NgramContext.BEGINNING_OF_SENTENCE.predictionCacheKey(),
            context("<S>").predictionCacheKey())
        assertEquals(adjacent.predictionCacheKey(), context("how", "are").predictionCacheKey())
    }
}
