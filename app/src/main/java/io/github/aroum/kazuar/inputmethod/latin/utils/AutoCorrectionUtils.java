/*
 * Copyright (C) 2011 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.aroum.kazuar.inputmethod.latin.utils;

import android.util.Log;

import io.github.aroum.kazuar.inputmethod.latin.SuggestedWords.SuggestedWordInfo;
import io.github.aroum.kazuar.inputmethod.latin.define.DebugFlags;

public final class AutoCorrectionUtils {
    private static final boolean DBG = DebugFlags.DEBUG_ENABLED;
    private static final String TAG = AutoCorrectionUtils.class.getSimpleName();

    private AutoCorrectionUtils() {
        // Purely static class: can't instantiate.
    }

    public static boolean suggestionExceedsThreshold(final SuggestedWordInfo suggestion,
            final SuggestedWordInfo runnerUp, final String consideredWord, final float threshold) {
        if (suggestion == null) return false;
        // Whitelist replacements are explicitly authorized by the dictionary.
        if (suggestion.isKindOf(SuggestedWordInfo.KIND_WHITELIST)) return true;
        if (!suggestion.isAprapreateForAutoCorrection()) return false;

        final float score = BinaryDictionaryUtils.calcNormalizedScore(
                consideredWord, suggestion.mWord, suggestion.mScore);
        final float runnerUpScore = runnerUp == null || runnerUp.isKindOf(SuggestedWordInfo.KIND_SHORTCUT)
                ? Float.NEGATIVE_INFINITY
                : BinaryDictionaryUtils.calcNormalizedScore(
                        consideredWord, runnerUp.mWord, runnerUp.mScore);
        final int length = consideredWord.codePointCount(0, consideredWord.length());
        final boolean accepted = isConfidentReplacement(score, runnerUpScore, length, threshold);
        if (DBG) {
            Log.d(TAG, "Autocorrection scores: " + score + ", " + runnerUpScore
                    + " (threshold " + threshold + ", accepted " + accepted + ")");
        }
        return accepted;
    }

    static boolean isConfidentReplacement(final float score, final float runnerUpScore,
            final int length, final float threshold) {
        // These initial weights are tuned independently of the candidate display order.
        final float shortWordMultiplier = length <= 3 ? 1.5f : 1f;
        final float minimumMargin = threshold * 0.25f * shortWordMultiplier;
        return Float.isFinite(score) && score >= threshold * shortWordMultiplier
                && score > runnerUpScore && score - runnerUpScore >= minimumMargin;
    }
}
