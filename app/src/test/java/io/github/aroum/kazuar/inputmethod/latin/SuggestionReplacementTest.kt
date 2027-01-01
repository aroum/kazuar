// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin

import io.github.aroum.kazuar.inputmethod.latin.SuggestedWords.SuggestedWordInfo
import io.github.aroum.kazuar.inputmethod.latin.settings.SettingsValuesForSuggestion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionReplacementTest {
    private val suggest = Suggest(DictionaryFacilitatorImpl())

    @Test fun macroPermissionAppliesToTheActualReplacement() {
        val macro = SuggestedWordInfo("expanded", "", 100, SuggestedWordInfo.KIND_SHORTCUT,
            Dictionary.DICTIONARY_USER_TYPED, SuggestedWordInfo.NOT_AN_INDEX,
            SuggestedWordInfo.NOT_A_CONFIDENCE)
        val enabled = SettingsValuesForSuggestion(false, false, false, true)
        val disabled = SettingsValuesForSuggestion(false, false, false, false)

        assertTrue(suggest.isAutoCorrectionCandidate(macro, null, "exp", enabled))
        assertFalse(suggest.isAutoCorrectionCandidate(macro, null, "exp", disabled))
        assertFalse(suggest.isAutoCorrectionCandidate(null, null, "exp", enabled))
    }
    @Test fun spaceFallbackScoreIsBoundedAndUsesDictionaryFrequency() {
        assertTrue(Suggest.splitCandidateScore(120) > Suggest.splitCandidateScore(30))
        assertTrue(Suggest.splitCandidateScore(0) == 0)
        assertTrue(Suggest.splitCandidateScore(255) == 250_000)
        assertTrue(Suggest.splitCandidateScore(1000) == 250_000)
    }
    @Test fun explicitRussianYoTakesPrecedenceOverDisplayPreference() {
        assertFalse(Suggest.shouldFoldRussianYo("всё", true))
        assertFalse(Suggest.shouldFoldRussianYo("ВСЁ", true))
        assertTrue(Suggest.shouldFoldRussianYo("все", true))
        assertFalse(Suggest.shouldFoldRussianYo("все", false))
    }

    @Test fun RussianYoAlternativesPreserveCaseAndOtherLetters() {
        assertTrue(Suggest.differsOnlyByRussianYo("все", "всё"))
        assertTrue(Suggest.differsOnlyByRussianYo("ЕЩЕ", "ЕЩЁ"))
        assertFalse(Suggest.differsOnlyByRussianYo("Все", "всё"))
        assertFalse(Suggest.differsOnlyByRussianYo("лес", "лёд"))
        assertFalse(Suggest.differsOnlyByRussianYo("все", "все"))
    }

    @Test fun weakOrUnscoredCandidatesNeverTriggerAutoReplacement() {
        val enabled = SettingsValuesForSuggestion(false, false, false, true)
        val urlLike = SuggestedWordInfo("example.org", "", 10, SuggestedWordInfo.KIND_CORRECTION,
            Dictionary.DICTIONARY_USER_TYPED, SuggestedWordInfo.NOT_AN_INDEX,
            SuggestedWordInfo.NOT_A_CONFIDENCE)
        val numeric = SuggestedWordInfo("12345", "", 10, SuggestedWordInfo.KIND_CORRECTION,
            Dictionary.DICTIONARY_USER_TYPED, SuggestedWordInfo.NOT_AN_INDEX,
            SuggestedWordInfo.NOT_A_CONFIDENCE)

        suggest.setAutoCorrectionThreshold(0.067f)
        assertFalse(suggest.isAutoCorrectionCandidate(null, null, "https://example.com", enabled))
        assertFalse(suggest.isAutoCorrectionCandidate(urlLike, null, "example.com", enabled))
        assertFalse(suggest.isAutoCorrectionCandidate(numeric, null, "1234", enabled))
    }

    @Test fun shortcutPermissionDoesNotOverrideNullReplacement() {
        val enabled = SettingsValuesForSuggestion(false, false, false, true)
        val disabled = SettingsValuesForSuggestion(false, false, false, false)
        assertFalse(suggest.isAutoCorrectionCandidate(null, null, "manual", enabled))
        assertFalse(suggest.isAutoCorrectionCandidate(null, null, "manual", disabled))
    }
}
