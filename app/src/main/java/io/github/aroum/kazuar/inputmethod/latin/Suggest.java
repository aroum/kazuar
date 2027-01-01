/*
 * Copyright (C) 2008 The Android Open Source Project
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

package io.github.aroum.kazuar.inputmethod.latin;

import android.text.TextUtils;
import android.util.Log;
import android.util.LruCache;

import io.github.aroum.kazuar.inputmethod.keyboard.Keyboard;
import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardId;
import io.github.aroum.kazuar.inputmethod.latin.personalization.BlockedWords;
import io.github.aroum.kazuar.inputmethod.latin.settings.LearnedWordsEditor;
import io.github.aroum.kazuar.inputmethod.latin.SuggestedWords.SuggestedWordInfo;
import io.github.aroum.kazuar.inputmethod.latin.common.Constants;
import io.github.aroum.kazuar.inputmethod.latin.common.StringUtils;
import io.github.aroum.kazuar.inputmethod.latin.define.DebugFlags;
import io.github.aroum.kazuar.inputmethod.latin.settings.SettingsValuesForSuggestion;
import io.github.aroum.kazuar.inputmethod.latin.utils.AutoCorrectionUtils;
import io.github.aroum.kazuar.inputmethod.latin.utils.BinaryDictionaryUtils;
import io.github.aroum.kazuar.inputmethod.latin.utils.SuggestionResults;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import static io.github.aroum.kazuar.inputmethod.latin.define.DecoderSpecificConstants.SHOULD_AUTO_CORRECT_USING_NON_WHITE_LISTED_SUGGESTION;
import static io.github.aroum.kazuar.inputmethod.latin.define.DecoderSpecificConstants.SHOULD_REMOVE_PREVIOUSLY_REJECTED_SUGGESTION;

/**
 * This class loads a dictionary and provides a list of suggestions for a given sequence of
 * characters. This includes corrections and completions.
 */
public final class Suggest {
    public static final String TAG = Suggest.class.getSimpleName();

    // Session id for
    // {@link #getSuggestedWords(WordComposer,String,ProximityInfo,boolean,int)}.
    // We are sharing the same ID between typing and gesture to save RAM footprint.
    public static final int SESSION_ID_TYPING = 0;
    public static final int SESSION_ID_GESTURE = 0;

    // Close to -2**31
    private static final int SUPPRESS_SUGGEST_THRESHOLD = -2000000000;

    private static final boolean DBG = DebugFlags.DEBUG_ENABLED;
    private final DictionaryFacilitator mDictionaryFacilitator;

    private static final class PredictionCacheEntry {
        final ArrayList<SuggestedWordInfo> mSuggestionsList;
        @Nullable final ArrayList<SuggestedWordInfo> mRawSuggestions;
        final boolean mIsBeginningOfSentence;

        PredictionCacheEntry(final ArrayList<SuggestedWordInfo> suggestionsList,
                @Nullable final ArrayList<SuggestedWordInfo> rawSuggestions,
                final boolean isBeginningOfSentence) {
            mSuggestionsList = suggestionsList;
            mRawSuggestions = rawSuggestions;
            mIsBeginningOfSentence = isBeginningOfSentence;
        }
    }

    private static final int PREDICTION_CACHE_MAX_SIZE = 128;
    private final LruCache<String, PredictionCacheEntry> mPredictionCache =
            new LruCache<>(PREDICTION_CACHE_MAX_SIZE);

    public void clearPredictionCache() {
        mPredictionCache.evictAll();
    }

    private static final int MAXIMUM_AUTO_CORRECT_LENGTH_FOR_GERMAN = 12;
    private static final HashMap<String, Integer> sLanguageToMaximumAutoCorrectionWithSpaceLength =
            new HashMap<>();
    static {
        // TODO: should we add Finnish here?
        // TODO: This should not be hardcoded here but be written in the dictionary header
        sLanguageToMaximumAutoCorrectionWithSpaceLength.put(Locale.GERMAN.getLanguage(),
                MAXIMUM_AUTO_CORRECT_LENGTH_FOR_GERMAN);
    }

    private float mAutoCorrectionThreshold;
    private float mPlausibilityThreshold;

    public Suggest(final DictionaryFacilitator dictionaryFacilitator) {
        mDictionaryFacilitator = dictionaryFacilitator;
    }

    /**
     * Set the normalized-score threshold for a suggestion to be considered strong enough that we
     * will auto-correct to this.
     * @param threshold the threshold
     */
    public void setAutoCorrectionThreshold(final float threshold) {
        mAutoCorrectionThreshold = threshold;
    }

    /**
     * Set the normalized-score threshold for what we consider a "plausible" suggestion, in
     * the same dimension as the auto-correction threshold.
     * @param threshold the threshold
     */
    public void setPlausibilityThreshold(final float threshold) {
        mPlausibilityThreshold = threshold;
    }

    public interface OnGetSuggestedWordsCallback {
        void onGetSuggestedWords(final SuggestedWords suggestedWords);
    }

    public void getSuggestedWords(final WordComposer wordComposer,
            final NgramContext ngramContext, final Keyboard keyboard,
            final SettingsValuesForSuggestion settingsValuesForSuggestion,
            final boolean isCorrectionEnabled, final int inputStyle, final int sequenceNumber,
            final OnGetSuggestedWordsCallback callback) {
        android.os.Trace.beginSection("Kazuar.suggestions");
        try {
            if (wordComposer.isBatchMode()) {
                getSuggestedWordsForBatchInput(wordComposer, ngramContext, keyboard,
                        settingsValuesForSuggestion, inputStyle, sequenceNumber, callback);
            } else {
                getSuggestedWordsForNonBatchInput(wordComposer, ngramContext, keyboard,
                        settingsValuesForSuggestion, inputStyle, isCorrectionEnabled,
                        sequenceNumber, callback);
            }
        } finally {
            android.os.Trace.endSection();
        }
    }

    private static ArrayList<SuggestedWordInfo> getTransformedSuggestedWordInfoList(
            final WordComposer wordComposer, final SuggestionResults results,
            final int trailingSingleQuotesCount, final Locale defaultLocale,
            final boolean replaceYoWithYe) {
        final boolean shouldMakeSuggestionsAllUpperCase = wordComposer.isAllUpperCase()
                && !wordComposer.isResumed();
        final boolean isOnlyFirstCharCapitalized =
                wordComposer.isOrWillBeOnlyFirstCharCapitalized();

        final ArrayList<SuggestedWordInfo> suggestionsContainer = new ArrayList<>(results);
        final int suggestionsCount = suggestionsContainer.size();
        if (isOnlyFirstCharCapitalized || shouldMakeSuggestionsAllUpperCase
                || 0 != trailingSingleQuotesCount || replaceYoWithYe) {
            for (int i = 0; i < suggestionsCount; ++i) {
                final SuggestedWordInfo wordInfo = suggestionsContainer.get(i);
                final Locale wordLocale = wordInfo.mSourceDict.mLocale;
                final SuggestedWordInfo transformedWordInfo = getTransformedSuggestedWordInfo(
                        wordInfo, null == wordLocale ? defaultLocale : wordLocale,
                        shouldMakeSuggestionsAllUpperCase, isOnlyFirstCharCapitalized,
                        trailingSingleQuotesCount, replaceYoWithYe);
                suggestionsContainer.set(i, transformedWordInfo);
            }
        }
        return suggestionsContainer;
    }

    private static SuggestedWordInfo getWhitelistedWordInfoOrNull(
            @Nonnull final ArrayList<SuggestedWordInfo> suggestions) {
        if (suggestions.isEmpty()) {
            return null;
        }
        final SuggestedWordInfo firstSuggestedWordInfo = suggestions.get(0);
        if (!firstSuggestedWordInfo.isKindOf(SuggestedWordInfo.KIND_WHITELIST)) {
            return null;
        }
        return firstSuggestedWordInfo;
    }

    private static final Set<String> VALID_SINGLE_LETTER_WORDS_RU = new HashSet<>(
            Arrays.asList("а", "в", "и", "к", "о", "с", "у", "я"));
    private static final Set<String> VALID_SINGLE_LETTER_WORDS_EN = new HashSet<>(
            Arrays.asList("a", "i"));

    private int getWordFrequencyForSplit(final String part, final Locale locale) {
        if (TextUtils.isEmpty(part)) {
            return -1;
        }
        if (part.length() == 1) {
            final String lang = locale == null ? "" : locale.getLanguage();
            if ("ru".equalsIgnoreCase(lang)) {
                if (!VALID_SINGLE_LETTER_WORDS_RU.contains(part)) {
                    return -1;
                }
            } else if ("en".equalsIgnoreCase(lang)) {
                if (!VALID_SINGLE_LETTER_WORDS_EN.contains(part)) {
                    return -1;
                }
            } else {
                return -1;
            }
        }
        return mDictionaryFacilitator.getFrequency(part);
    }

    private SuggestedWordInfo getSpaceNeighborSplitSuggestion(final WordComposer wordComposer,
            final Keyboard keyboard, final Locale locale) {
        if (wordComposer == null || wordComposer.hasDigits()) {
            return null;
        }
        final String typedWordString = wordComposer.getTypedWord();
        if (TextUtils.isEmpty(typedWordString) || typedWordString.length() < 3) {
            return null;
        }
        if (keyboard == null) {
            return null;
        }
        final Set<Character> neighborChars = keyboard.getSpaceNeighborLetters();
        if (neighborChars == null || neighborChars.isEmpty()) {
            return null;
        }

        final Locale activeLocale = locale == null ? Locale.getDefault() : locale;
        final String lowerTyped = typedWordString.toLowerCase(activeLocale);
        if (lowerTyped.length() != typedWordString.length()) return null;
        final int len = lowerTyped.length();

        String bestCandidate = null;
        int bestScore = -1;
        int bestSplitIndex = -1;

        for (int i = 1; i < len - 1; i++) {
            final char c = lowerTyped.charAt(i);
            if (!neighborChars.contains(c)) {
                continue;
            }
            final String part1 = lowerTyped.substring(0, i);
            final int freq1 = getWordFrequencyForSplit(part1, activeLocale);
            if (freq1 < 0) {
                continue;
            }
            final String part2 = lowerTyped.substring(i + 1);
            final int freq2 = getWordFrequencyForSplit(part2, activeLocale);
            if (freq2 < 0) {
                continue;
            }

            final int totalScore = Math.min(freq1, freq2);
            if (totalScore > bestScore) {
                bestScore = totalScore;
                bestSplitIndex = i;

                final String originalPart1 = typedWordString.substring(0, i);
                final String originalPart2 = typedWordString.substring(i + 1);
                if (wordComposer.isAllUpperCase()) {
                    bestCandidate = originalPart1.toUpperCase(activeLocale) + " "
                            + originalPart2.toUpperCase(activeLocale);
                } else if (wordComposer.isOrWillBeOnlyFirstCharCapitalized()) {
                    bestCandidate = StringUtils.capitalizeFirstCodePoint(originalPart1, activeLocale)
                            + " " + originalPart2.toLowerCase(activeLocale);
                } else {
                    bestCandidate = originalPart1 + " " + originalPart2;
                }
            }
        }

        if (bestCandidate != null) {
            return new SuggestedWordInfo(
                    bestCandidate,
                    "" /* prevWordsContext */,
                    splitCandidateScore(bestScore),
                    SuggestedWordInfo.KIND_CORRECTION
                            | SuggestedWordInfo.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION,
                    Dictionary.DICTIONARY_USER_TYPED,
                    bestSplitIndex + 1 /* indexOfTouchPointOfSecondWord */,
                    SuggestedWordInfo.NOT_A_CONFIDENCE);
        }
        return null;
    }

    static int splitCandidateScore(final int frequency) {
        // Dictionary probabilities are 8-bit. Limit this fallback to a quarter of the
        // native score scale because a nearby letter alone cannot confirm a space error.
        return Math.min(255, Math.max(0, frequency)) * 250_000 / 255;
    }

    // Retrieves suggestions for non-batch input (typing, recorrection, predictions...)
    // and calls the callback function with the suggestions.
    private void getSuggestedWordsForNonBatchInput(final WordComposer wordComposer,
            final NgramContext ngramContext, final Keyboard keyboard,
            final SettingsValuesForSuggestion settingsValuesForSuggestion,
            final int inputStyleIfNotPrediction, final boolean isCorrectionEnabled,
            final int sequenceNumber, final OnGetSuggestedWordsCallback callback) {
        final String typedWordString = wordComposer.getTypedWord();
        final boolean replaceYo = shouldFoldRussianYo(typedWordString,
                settingsValuesForSuggestion != null && settingsValuesForSuggestion.mReplaceYoWithYe);
        final boolean splitSpaceNeighborWords = settingsValuesForSuggestion != null
                && settingsValuesForSuggestion.mSplitSpaceNeighborWords;
        final String applicationPackage = settingsValuesForSuggestion == null
                ? null : settingsValuesForSuggestion.mApplicationPackage;
        final int blockedGeneration = BlockedWords.generation();
        final int learnedWordsRevision = LearnedWordsEditor.revision();
        final boolean resultsArePredictions = !wordComposer.isComposingWord();
        if (resultsArePredictions && mDictionaryFacilitator.hasAtLeastOneInitializedMainDictionary()) {
            final Locale locale = mDictionaryFacilitator.getLocale();
            final String cacheKey = predictionCacheKey(locale, ngramContext, replaceYo,
                    settingsValuesForSuggestion, applicationPackage, blockedGeneration,
                    learnedWordsRevision);
            final PredictionCacheEntry cached = mPredictionCache.get(cacheKey);
            if (cached != null) {
                final ArrayList<SuggestedWordInfo> suggestionsList = new ArrayList<>(cached.mSuggestionsList);
                final ArrayList<SuggestedWordInfo> rawSuggestions = cached.mRawSuggestions != null
                        ? new ArrayList<>(cached.mRawSuggestions) : null;
                final SuggestedWordInfo typedWordInfo = new SuggestedWordInfo(
                        "", "" /* prevWordsContext */, SuggestedWordInfo.MAX_SCORE,
                        SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED,
                        SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE);
                final int inputStyle = cached.mIsBeginningOfSentence
                        ? SuggestedWords.INPUT_STYLE_BEGINNING_OF_SENTENCE_PREDICTION
                        : SuggestedWords.INPUT_STYLE_PREDICTION;
                callback.onGetSuggestedWords(new SuggestedWords(
                        suggestionsList, rawSuggestions, typedWordInfo,
                        false /* typedWordValid */,
                        false /* willAutoCorrect */,
                        false /* isObsoleteSuggestions */,
                        inputStyle, sequenceNumber));
                return;
            }
        }

        final int trailingSingleQuotesCount =
                StringUtils.getTrailingSingleQuotesCount(typedWordString);
        final String consideredWord = trailingSingleQuotesCount > 0
                ? typedWordString.substring(0, typedWordString.length() - trailingSingleQuotesCount)
                : typedWordString;

        final SuggestionResults suggestionResults = mDictionaryFacilitator.getSuggestionResults(
                keyboard.calibratedTouches(wordComposer.getComposedDataSnapshot()), ngramContext, keyboard,
                settingsValuesForSuggestion, SESSION_ID_TYPING, inputStyleIfNotPrediction);
        final Locale locale = mDictionaryFacilitator.getLocale();
        final ArrayList<SuggestedWordInfo> suggestionsContainer =
                getTransformedSuggestedWordInfoList(wordComposer, suggestionResults,
                        trailingSingleQuotesCount, locale, replaceYo);

        if (resultsArePredictions && mDictionaryFacilitator.hasAtLeastOneInitializedMainDictionary()) {
            addContextPredictions(suggestionsContainer, locale, ngramContext, replaceYo);
        }

        boolean foundInDictionary = false;
        Dictionary sourceDictionaryOfRemovedWord = null;
        for (final SuggestedWordInfo info : suggestionsContainer) {
            // Search for the best dictionary, defined as the first one with the highest match
            // quality we can find.
            if (!foundInDictionary && typedWordString.equals(info.mWord)) {
                // Use this source if the old match had lower quality than this match
                sourceDictionaryOfRemovedWord = info.mSourceDict;
                foundInDictionary = true;
                break;
            }
        }

        final SuggestedWordInfo splitSuggestion;
        if (splitSpaceNeighborWords && !foundInDictionary && !mDictionaryFacilitator.isValidSuggestionWord(typedWordString)) {
            splitSuggestion = getSpaceNeighborSplitSuggestion(wordComposer, keyboard, locale);
            if (splitSuggestion != null) {
                int index = 0;
                while (index < suggestionsContainer.size()
                        && suggestionsContainer.get(index).mScore >= splitSuggestion.mScore) {
                    index++;
                }
                suggestionsContainer.add(index, splitSuggestion);
            }
        } else {
            splitSuggestion = null;
        }

        suggestionsContainer.removeIf(info -> !typedWordString.equals(info.mWord)
                && mDictionaryFacilitator.isBlockedSuggestion(info.mWord));
        final int typedWordIndex = SuggestedWordInfo.removeDups(typedWordString, suggestionsContainer);

        final SuggestedWordInfo whitelistedWordInfo =
                getWhitelistedWordInfoOrNull(suggestionsContainer);
        final String whitelistedWord = whitelistedWordInfo == null
                ? null : whitelistedWordInfo.mWord;
        // resultsArePredictions was determined at the start of this method

        // We allow auto-correction if whitelisting is not required or the word is whitelisted,
        // or if the word had more than one char and was not suggested.
        final boolean allowsToBeAutoCorrected =
                (SHOULD_AUTO_CORRECT_USING_NON_WHITE_LISTED_SUGGESTION || whitelistedWord != null)
                || (consideredWord.length() > 1 && (sourceDictionaryOfRemovedWord == null));

        final SuggestedWordInfo replacement = suggestionsContainer.isEmpty()
                ? null : suggestionsContainer.get(0);
        final boolean canAutoCorrect = isCorrectionEnabled
                && allowsToBeAutoCorrected
                && !resultsArePredictions
                && !wordComposer.hasDigits()
                && !wordComposer.isMostlyCaps()
                && !wordComposer.isResumed()
                && keyboard.mId.mMode != KeyboardId.MODE_URL
                && keyboard.mId.mMode != KeyboardId.MODE_EMAIL
                && mDictionaryFacilitator.hasAtLeastOneInitializedMainDictionary();
        final boolean preservesRussianSpelling = replacement == null
                || !differsOnlyByRussianYo(consideredWord, replacement.mWord)
                || !mDictionaryFacilitator.isValidSuggestionWord(consideredWord);
        final boolean hasAutoCorrection = canAutoCorrect && preservesRussianSpelling
                && isAutoCorrectionCandidate(
                replacement, suggestionsContainer.size() > 1 ? suggestionsContainer.get(1) : null,
                consideredWord, settingsValuesForSuggestion);

        rankForApplication(suggestionsContainer, applicationPackage,
                hasAutoCorrection, consideredWord, settingsValuesForSuggestion);

        final SuggestedWordInfo typedWordInfo = new SuggestedWordInfo(typedWordString,
                "" /* prevWordsContext */, SuggestedWordInfo.MAX_SCORE,
                SuggestedWordInfo.KIND_TYPED,
                null == sourceDictionaryOfRemovedWord ? Dictionary.DICTIONARY_USER_TYPED
                        : sourceDictionaryOfRemovedWord,
                SuggestedWordInfo.NOT_AN_INDEX /* indexOfTouchPointOfSecondWord */,
                SuggestedWordInfo.NOT_A_CONFIDENCE /* autoCommitFirstWordConfidence */);
        if (!TextUtils.isEmpty(typedWordString)) {
            suggestionsContainer.add(0, typedWordInfo);
        }

        final ArrayList<SuggestedWordInfo> suggestionsList;
        if (DBG && !suggestionsContainer.isEmpty()) {
            suggestionsList = getSuggestionsInfoListWithDebugInfo(typedWordString,
                    suggestionsContainer);
        } else {
            suggestionsList = suggestionsContainer;
        }

        final int inputStyle;
        if (resultsArePredictions) {
            inputStyle = suggestionResults.mIsBeginningOfSentence
                ? SuggestedWords.INPUT_STYLE_BEGINNING_OF_SENTENCE_PREDICTION
                : SuggestedWords.INPUT_STYLE_PREDICTION;
        } else {
            inputStyle = inputStyleIfNotPrediction;
        }

        if (resultsArePredictions && mDictionaryFacilitator.hasAtLeastOneInitializedMainDictionary()) {
            final String cacheKey = predictionCacheKey(locale, ngramContext, replaceYo,
                    settingsValuesForSuggestion, applicationPackage, blockedGeneration,
                    learnedWordsRevision);
            mPredictionCache.put(cacheKey, new PredictionCacheEntry(
                    new ArrayList<>(suggestionsList),
                    suggestionResults.mRawSuggestions != null
                            ? new ArrayList<>(suggestionResults.mRawSuggestions) : null,
                    suggestionResults.mIsBeginningOfSentence));
        }

        final boolean isTypedWordValid = typedWordIndex > -1
                || (!resultsArePredictions && !allowsToBeAutoCorrected);
        callback.onGetSuggestedWords(new SuggestedWords(suggestionsList,
                suggestionResults.mRawSuggestions, typedWordInfo,
                isTypedWordValid,
                hasAutoCorrection /* willAutoCorrect */,
                false /* isObsoleteSuggestions */, inputStyle, sequenceNumber));
    }

    // Retrieves suggestions for the batch input
    // and calls the callback function with the suggestions.
    private void getSuggestedWordsForBatchInput(final WordComposer wordComposer,
            final NgramContext ngramContext, final Keyboard keyboard,
            final SettingsValuesForSuggestion settingsValuesForSuggestion,
            final int inputStyle, final int sequenceNumber,
            final OnGetSuggestedWordsCallback callback) {
        final SuggestionResults suggestionResults = mDictionaryFacilitator.getSuggestionResults(
                wordComposer.getComposedDataSnapshot(), ngramContext, keyboard,
                settingsValuesForSuggestion, SESSION_ID_GESTURE, inputStyle);

        // For transforming words that don't come from a dictionary, because it's our best bet
        final Locale locale = mDictionaryFacilitator.getLocale();
        final ArrayList<SuggestedWordInfo> suggestionsContainer =
                new ArrayList<>(suggestionResults);
        final int suggestionsCount = suggestionsContainer.size();
        final boolean isFirstCharCapitalized = wordComposer.wasShiftedNoLock();
        final boolean isAllUpperCase = wordComposer.isAllUpperCase();
        final boolean replaceYoWithYe = settingsValuesForSuggestion != null
                && settingsValuesForSuggestion.mReplaceYoWithYe;
        if (isFirstCharCapitalized || isAllUpperCase || replaceYoWithYe) {
            for (int i = 0; i < suggestionsCount; ++i) {
                final SuggestedWordInfo wordInfo = suggestionsContainer.get(i);
                final Locale wordlocale = wordInfo.mSourceDict.mLocale;
                final SuggestedWordInfo transformedWordInfo = getTransformedSuggestedWordInfo(
                        wordInfo, null == wordlocale ? locale : wordlocale, isAllUpperCase,
                        isFirstCharCapitalized, 0 /* trailingSingleQuotesCount */, replaceYoWithYe);
                suggestionsContainer.set(i, transformedWordInfo);
            }
        }

        if (SHOULD_REMOVE_PREVIOUSLY_REJECTED_SUGGESTION
                && suggestionsContainer.size() > 1
                && TextUtils.equals(suggestionsContainer.get(0).mWord,
                   wordComposer.getRejectedBatchModeSuggestion())) {
            final SuggestedWordInfo rejected = suggestionsContainer.remove(0);
            suggestionsContainer.add(1, rejected);
        }
        suggestionsContainer.removeIf(info -> mDictionaryFacilitator.isBlockedSuggestion(info.mWord));
        SuggestedWordInfo.removeDups(null /* typedWord */, suggestionsContainer);

        // For some reason some suggestions with MIN_VALUE are making their way here.
        // TODO: Find a more robust way to detect distracters.
        for (int i = suggestionsContainer.size() - 1; i >= 0; --i) {
            if (suggestionsContainer.get(i).mScore < SUPPRESS_SUGGEST_THRESHOLD) {
                suggestionsContainer.remove(i);
            }
        }

        // In the batch input mode, the most relevant suggested word should act as a "typed word"
        // (typedWordValid=true), not as an "auto correct word" (willAutoCorrect=false).
        // Note that because this method is never used to get predictions, there is no need to
        // modify inputType such in getSuggestedWordsForNonBatchInput.
        final SuggestedWordInfo pseudoTypedWordInfo = suggestionsContainer.isEmpty() ? null
                : suggestionsContainer.get(0);

        callback.onGetSuggestedWords(new SuggestedWords(suggestionsContainer,
                suggestionResults.mRawSuggestions,
                pseudoTypedWordInfo,
                true /* typedWordValid */,
                false /* willAutoCorrect */,
                false /* isObsoleteSuggestions */,
                inputStyle, sequenceNumber));
    }

    private static ArrayList<SuggestedWordInfo> getSuggestionsInfoListWithDebugInfo(
            final String typedWord, final ArrayList<SuggestedWordInfo> suggestions) {
        final SuggestedWordInfo typedWordInfo = suggestions.get(0);
        typedWordInfo.setDebugString("+");
        final int suggestionsSize = suggestions.size();
        final ArrayList<SuggestedWordInfo> suggestionsList = new ArrayList<>(suggestionsSize);
        suggestionsList.add(typedWordInfo);
        // Note: i here is the index in mScores[], but the index in mSuggestions is one more
        // than i because we added the typed word to mSuggestions without touching mScores.
        for (int i = 0; i < suggestionsSize - 1; ++i) {
            final SuggestedWordInfo cur = suggestions.get(i + 1);
            final float normalizedScore = BinaryDictionaryUtils.calcNormalizedScore(
                    typedWord, cur.toString(), cur.mScore);
            final String scoreInfoString;
            if (normalizedScore > 0) {
                scoreInfoString = String.format(
                        Locale.ROOT, "%d (%4.2f), %s", cur.mScore, normalizedScore,
                        cur.mSourceDict.mDictType);
            } else {
                scoreInfoString = Integer.toString(cur.mScore);
            }
            cur.setDebugString(scoreInfoString);
            suggestionsList.add(cur);
        }
        return suggestionsList;
    }

    /**
     * Computes whether this suggestion should be blocked or not in this language
     *
     * This function implements a filter that avoids auto-correcting to suggestions that contain
     * spaces that are above a certain language-dependent character limit. In languages like German
     * where it's possible to concatenate many words, it often happens our dictionary does not
     * have the longer words. In this case, we offer a lot of unhelpful suggestions that contain
     * one or several spaces. Ideally we should understand what the user wants and display useful
     * suggestions by improving the dictionary and possibly having some specific logic. Until
     * that's possible we should avoid displaying unhelpful suggestions. But it's hard to tell
     * whether a suggestion is useful or not. So at least for the time being we block
     * auto-correction when the suggestion is long and contains a space, which should avoid the
     * worst damage.
     * This function is implementing that filter. If the language enforces no such limit, then it
     * always returns true. If the suggestion contains no space, it also returns true. Otherwise,
     * it checks the length against the language-specific limit.
     *
     * @param info the suggestion info
     * @return whether it's fine to auto-correct to this.
     */
    private static String predictionCacheKey(final Locale locale, final NgramContext context,
            final boolean replaceYo, final SettingsValuesForSuggestion settings,
            final String applicationPackage, final int blockedGeneration, final int historyRevision) {
        return (locale == null ? "" : locale.toLanguageTag()) + ":" + replaceYo + ":"
                + (settings != null && settings.mBlockPotentiallyOffensive) + ":"
                + applicationPackage + ":" + blockedGeneration + ":" + historyRevision + ":"
                + (context == null ? "" : context.predictionCacheKey());
    }

    private void addContextPredictions(final ArrayList<SuggestedWordInfo> suggestions,
            final Locale locale, final NgramContext context, final boolean replaceYo) {
        int index = 0;
        final int highestScore = suggestions.isEmpty() ? 0 : suggestions.get(0).mScore;
        for (final String word : ContextPredictions.forContext(locale, context)) {
            if (!mDictionaryFacilitator.isValidSuggestionWord(word)
                    || mDictionaryFacilitator.isBlockedSuggestion(word)) continue;
            final String display = replaceYo ? foldRussianYo(word) : word;
            if (mDictionaryFacilitator.isBlockedSuggestion(display)) continue;
            suggestions.removeIf(info -> info.mWord.equals(display));
            final int score = (int) Math.min(Integer.MAX_VALUE,
                    (long) highestScore + 30_000 - 10_000 * index);
            suggestions.add(index++, new SuggestedWordInfo(display, "",
                    score, SuggestedWordInfo.KIND_PREDICTION, Dictionary.DICTIONARY_USER_TYPED,
                    SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE));
        }
    }

    private void rankForApplication(final ArrayList<SuggestedWordInfo> candidates,
            final String app, final boolean alreadyAllowsReplacement, final String typed,
            final SettingsValuesForSuggestion settings) {
        if (app == null || candidates.size() < 2) return;
        final SuggestedWordInfo original = candidates.get(0);
        if (original.isKindOf(SuggestedWordInfo.KIND_SHORTCUT)
                || original.isKindOf(SuggestedWordInfo.KIND_WHITELIST)) return;
        final java.util.IdentityHashMap<SuggestedWordInfo, Long> scores = new java.util.IdentityHashMap<>();
        boolean hasBonus = false;
        for (final SuggestedWordInfo candidate : candidates) {
            final int bonus = mDictionaryFacilitator.getAppWordBonus(app, candidate.mWord);
            scores.put(candidate, (long) candidate.mScore + bonus);
            hasBonus |= bonus > 0;
        }
        if (!hasBonus) return;
        candidates.sort((first, second) -> Long.compare(scores.get(second), scores.get(first)));
        final SuggestedWordInfo highest = candidates.get(0);
        if (alreadyAllowsReplacement && highest != original
                && (highest.isKindOf(SuggestedWordInfo.KIND_SHORTCUT)
                        || highest.isKindOf(SuggestedWordInfo.KIND_WHITELIST)
                        || (differsOnlyByRussianYo(typed, highest.mWord)
                                && mDictionaryFacilitator.isValidSuggestionWord(typed))
                        || !isAutoCorrectionCandidate(highest, null, typed, settings))) {
            candidates.remove(original);
            candidates.add(0, original);
        }
    }

    boolean isAutoCorrectionCandidate(final SuggestedWordInfo replacement,
            final SuggestedWordInfo runnerUp,
            final String consideredWord, final SettingsValuesForSuggestion settings) {
        if (replacement == null) return false;
        final int rejections = mDictionaryFacilitator.getCorrectionRejections(
                consideredWord, replacement.mWord);
        if (rejections >= 2) return false;
        if (replacement.isKindOf(SuggestedWordInfo.KIND_SHORTCUT)) {
            return settings != null && settings.mEnableMacroReplacements;
        }
        return AutoCorrectionUtils.suggestionExceedsThreshold(
                replacement, runnerUp, consideredWord,
                mAutoCorrectionThreshold + 0.10f * rejections)
                && isAllowedByAutoCorrectionWithSpaceFilter(replacement);
    }

    private static boolean isAllowedByAutoCorrectionWithSpaceFilter(final SuggestedWordInfo info) {
        final Locale locale = info.mSourceDict.mLocale;
        if (null == locale) {
            return true;
        }
        final Integer maximumLengthForThisLanguage =
                sLanguageToMaximumAutoCorrectionWithSpaceLength.get(locale.getLanguage());
        if (null == maximumLengthForThisLanguage) {
            // This language does not enforce a maximum length to auto-correction
            return true;
        }
        return info.mWord.length() <= maximumLengthForThisLanguage
                || -1 == info.mWord.indexOf(Constants.CODE_SPACE);
    }

    static boolean shouldFoldRussianYo(final String typedWord, final boolean prefersYe) {
        return prefersYe && typedWord.indexOf('ё') < 0 && typedWord.indexOf('Ё') < 0;
    }

    static boolean differsOnlyByRussianYo(final String typedWord, final String candidate) {
        return !typedWord.equals(candidate) && foldRussianYo(typedWord).equals(foldRussianYo(candidate));
    }

    private static String foldRussianYo(final String word) {
        return word.replace('ё', 'е').replace('Ё', 'Е');
    }

    /* package for test */ static SuggestedWordInfo getTransformedSuggestedWordInfo(
            final SuggestedWordInfo wordInfo, final Locale locale, final boolean isAllUpperCase,
            final boolean isOnlyFirstCharCapitalized, final int trailingSingleQuotesCount,
            final boolean replaceYoWithYe) {
        final StringBuilder sb = new StringBuilder(wordInfo.mWord.length());
        if (isAllUpperCase) {
            sb.append(wordInfo.mWord.toUpperCase(locale));
        } else if (isOnlyFirstCharCapitalized) {
            sb.append(StringUtils.capitalizeFirstCodePoint(wordInfo.mWord, locale));
        } else {
            sb.append(wordInfo.mWord);
        }
        // Appending quotes is here to help people quote words. However, it's not helpful
        // when they type words with quotes toward the end like "it's" or "didn't", where
        // it's more likely the user missed the last character (or didn't type it yet).
        final int quotesToAppend = trailingSingleQuotesCount
                - (-1 == wordInfo.mWord.indexOf(Constants.CODE_SINGLE_QUOTE) ? 0 : 1);
        for (int i = quotesToAppend - 1; i >= 0; --i) {
            sb.appendCodePoint(Constants.CODE_SINGLE_QUOTE);
        }
        String transformedWord = sb.toString();
        if (replaceYoWithYe) {
            transformedWord = foldRussianYo(transformedWord);
        }
        return new SuggestedWordInfo(transformedWord, wordInfo.mPrevWordsContext,
                wordInfo.mScore, wordInfo.mKindAndFlags,
                wordInfo.mSourceDict, wordInfo.mIndexOfTouchPointOfSecondWord,
                wordInfo.mAutoCommitFirstWordConfidence);
    }

    /* package for test */ static SuggestedWordInfo getTransformedSuggestedWordInfo(
            final SuggestedWordInfo wordInfo, final Locale locale, final boolean isAllUpperCase,
            final boolean isOnlyFirstCharCapitalized, final int trailingSingleQuotesCount) {
        return getTransformedSuggestedWordInfo(wordInfo, locale, isAllUpperCase,
                isOnlyFirstCharCapitalized, trailingSingleQuotesCount, false /* replaceYoWithYe */);
    }
}
