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

        assertTrue(suggest.isAutoCorrectionCandidate(macro, null, null, "exp", enabled))
        assertFalse(suggest.isAutoCorrectionCandidate(macro, null, null, "exp", disabled))
        assertFalse(suggest.isAutoCorrectionCandidate(null, null, null, "exp", enabled))
    }
}
