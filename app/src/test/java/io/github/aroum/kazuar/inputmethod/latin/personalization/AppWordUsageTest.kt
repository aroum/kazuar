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
class AppWordUsageTest {
    @Test fun bonusIsCappedDecaysAndIsScopedToAppAndLanguage() {
        val prefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences(AppWordUsage.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val usage = AppWordUsage(prefs)
        repeat(10) { usage.record(Locale.US, "com.example.mail", "Proposal", 100) }

        assertEquals(40_000, AppWordUsage(prefs).bonus(Locale.US, "com.example.mail", "proposal", 100))
        assertEquals(30_000, usage.bonus(Locale.US, "com.example.mail", "proposal", 114))
        assertEquals(0, usage.bonus(Locale.US, "com.example.mail", "proposal", 156))
        assertEquals(0, usage.bonus(Locale.UK, "com.example.mail", "proposal", 100))
        assertEquals(0, usage.bonus(Locale.US, "com.example.chat", "proposal", 100))
        assertEquals(0, usage.bonus(Locale.US, null, "proposal", 100))
    }
}
