// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.aroum.kazuar.inputmethod.latin.NgramContext
import io.github.aroum.kazuar.inputmethod.latin.personalization.PersonalizationHelper
import io.github.aroum.kazuar.inputmethod.latin.personalization.UserHistoryDictionary
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class LearnedWordsEditorTest {
    @Test fun learnedWordCanBeReadRenamedAndDeleted() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locale = Locale.forLanguageTag("qaa")
        val dictionary = PersonalizationHelper.getUserHistoryDictionary(context, locale, null)
        val old = "learnedword"
        val replacement = "renamedword"
        try {
            UserHistoryDictionary.addToDictionary(dictionary, NgramContext.EMPTY_PREV_WORDS_INFO,
                old, true, (System.currentTimeMillis() / 1000).toInt())
            assertTrue(LearnedWordsEditor.words(context, locale).contains(old))

            LearnedWordsEditor.edit(context, locale, old, replacement)
            val afterEdit = LearnedWordsEditor.words(context, locale)
            assertFalse(afterEdit.contains(old))
            assertTrue(afterEdit.contains(replacement))

            LearnedWordsEditor.edit(context, locale, replacement, null)
            assertFalse(LearnedWordsEditor.words(context, locale).contains(replacement))
        } finally {
            dictionary.removeUnigramEntryDynamically(old)
            dictionary.removeUnigramEntryDynamically(replacement)
            dictionary.flushSync()
        }
    }
}
