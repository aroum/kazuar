// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.keyboard

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class TouchCalibrationTest {
    @Test fun normalizedOffsetsScaleIndependentlyAndReset() {
        val prefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences(TouchCalibration.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val model = TouchCalibration(prefs)
        val profile = "ru:portrait"
        val key = 'п'.code
        repeat(11) { model.observe(profile, key, 4, -3, 40, 60) }
        assertEquals(0, model.offsetX(profile, key, 60))
        model.observe(profile, key, 50, -30, 40, 60)
        assertEquals(0, model.offsetX(profile, key, 60))
        model.observe(profile, key, 4, -3, 40, 60)
        val restored = TouchCalibration(prefs)
        assertEquals(6, restored.offsetX(profile, key, 60))
        assertEquals(-4, restored.offsetY(profile, key, 80))
        assertEquals(0, restored.offsetX("ru:landscape", key, 60))
        restored.reset()
        assertEquals(0, model.offsetX(profile, key, 60))
    }
}
