// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.personalization

import android.content.Context
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PendingWordsTest {
    private val prefs get() = RuntimeEnvironment.getApplication()
        .getSharedPreferences(PendingWords.PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Test fun repeatedTypingConfirmsAcrossInstancesWithoutCountingDuplicateEvents() {
        assertFalse(PendingWords(prefs).confirm(Locale.US, "newword", 100, false))
        assertFalse(PendingWords(prefs).confirm(Locale.US, "newword", 100, false))
        assertTrue(PendingWords(prefs).confirm(Locale.US, "newword", 101, false))
    }

    @Test fun explicitChoiceConfirmsImmediatelyAndDeletingDropsPendingEvidence() {
        val pending = PendingWords(prefs)
        assertTrue(pending.confirm(Locale.US, "explicit", 100, true))
        assertFalse(pending.confirm(Locale.US, "typo", 100, false))
        pending.forget(Locale.US, "typo")
        assertFalse(pending.confirm(Locale.US, "typo", 101, false))
    }

    @Test fun staleEvidenceAndEvidenceInAnotherLocaleDoNotConfirmWord() {
        val pending = PendingWords(prefs)
        assertFalse(pending.confirm(Locale.US, "word", 100, false))
        assertFalse(pending.confirm(Locale.UK, "word", 101, false))
        assertFalse(pending.confirm(Locale.US, "word", 100 + 31L * 24 * 60 * 60, false))
    }
}
