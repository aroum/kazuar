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

    @Test fun cautiousReplacementsAreASubsetOfBalancedAndAggressiveModes() {
        val cautious = 0.185f
        val balanced = 0.040f
        val aggressive = 0.025f
        val scores = listOf(0.05f, 0.12f, 0.2f, 0.35f, 0.6f, 0.9f)
        val runnerUps = listOf(0.0f, 0.04f, 0.1f, 0.19f, 0.3f)
        val lengths = listOf(2, 3, 4, 6, 9)
        for (score in scores) {
            for (runnerUp in runnerUps) {
                for (length in lengths) {
                    val inCautious = AutoCorrectionUtils.isConfidentReplacement(
                        score, runnerUp, length, cautious)
                    val inBalanced = AutoCorrectionUtils.isConfidentReplacement(
                        score, runnerUp, length, balanced)
                    val inAggressive = AutoCorrectionUtils.isConfidentReplacement(
                        score, runnerUp, length, aggressive)
                    if (inCautious) {
                        assertTrue("Balanced must include cautious ($score, $runnerUp, $length)",
                            inBalanced)
                    }
                    if (inBalanced) {
                        assertTrue("Aggressive must include balanced ($score, $runnerUp, $length)",
                            inAggressive)
                    }
                }
            }
        }
    }
}
