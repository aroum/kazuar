// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.personalization

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CorrectionRejectionsTest {
    private val prefs get() = RuntimeEnvironment.getApplication()
        .getSharedPreferences(CorrectionRejections.PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val russian = Locale.forLanguageTag("ru")

    @Test fun repeatedUndoTemporarilySuppressesOnlyTheRejectedPair() {
        val rejections = CorrectionRejections(prefs)
        rejections.record(russian, "щас", "сейчас", 100)
        assertEquals(1, rejections.getCount(russian, "щас", "сейчас", 100))
        rejections.record(russian, "щас", "сейчас", 101)
        val restored = CorrectionRejections(prefs)
        assertEquals(2, restored.getCount(russian, "щас", "сейчас", 101))
        assertEquals(0, restored.getCount(russian, "щас", "час", 101))
        assertEquals(0, restored.getCount(Locale.US, "щас", "сейчас", 101))
        assertEquals(1, restored.getCount(russian, "щас", "сейчас", 101 + 14L * 86400))
        assertEquals(0, restored.getCount(russian, "щас", "сейчас", 101 + 28L * 86400))
    }
}
