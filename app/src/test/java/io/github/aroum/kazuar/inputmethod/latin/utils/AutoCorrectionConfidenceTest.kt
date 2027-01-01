// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.utils

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoCorrectionConfidenceTest {
    @Test fun closeCompetitorsAndShortWordsRequireMoreConfidence() {
        assertFalse(AutoCorrectionUtils.isConfidentReplacement(0.2f, 0.19f, 6, 0.185f))
        assertTrue(AutoCorrectionUtils.isConfidentReplacement(0.2f, 0.19f, 6, 0.025f))
        assertFalse(AutoCorrectionUtils.isConfidentReplacement(0.2f, 0.1f, 3, 0.185f))
        assertTrue(AutoCorrectionUtils.isConfidentReplacement(0.2f, 0.1f, 6, 0.185f))
    }

    @Test fun nonFiniteScoresAndTiesNeverTriggerReplacement() {
        assertFalse(AutoCorrectionUtils.isConfidentReplacement(Float.NaN, 0f, 6, 0.067f))
        assertFalse(AutoCorrectionUtils.isConfidentReplacement(0.5f, 0.5f, 6, 0.025f))
        assertTrue(AutoCorrectionUtils.isConfidentReplacement(0.5f, Float.NEGATIVE_INFINITY, 6, 0.185f))
    }
}
