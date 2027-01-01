// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin;

import android.content.Context;
import android.content.res.AssetFileDescriptor;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import io.github.aroum.kazuar.inputmethod.latin.common.ComposedData;
import io.github.aroum.kazuar.inputmethod.latin.common.InputPointers;
import io.github.aroum.kazuar.inputmethod.latin.settings.SettingsValuesForSuggestion;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class DictionaryQualityTest {
    @Test public void russianDictionaryRecognizesCommonWordsAndPredictsContinuation()
            throws Exception {
        checkDictionary(R.raw.main_ru, Locale.forLanguageTag("ru"), "привет", "доброе", "утро");
    }

    @Test public void russianBaselineCoversConversationalWordsPairsAndBoundaries()
            throws Exception {
        withDictionary(R.raw.main_ru, Locale.forLanguageTag("ru"), dictionary -> {
            assertKnown(dictionary, "привет", "как", "дела", "спасибо", "нейросеть",
                    "всё", "все", "ещё", "еще");
            assertTopPrediction(dictionary, List.of("как"), "дела");
            assertTopPrediction(dictionary, List.of("доброе"), "утро");
            assertTopPrediction(dictionary, List.of("спасибо"), "за");
            // Sentence boundary must not carry the previous word's continuation context.
            var afterBoundary = dictionary.getSuggestions(
                    new ComposedData(new InputPointers(1), false, ""),
                    NgramContext.BEGINNING_OF_SENTENCE,
                    0, new SettingsValuesForSuggestion(false), 0, 1f, null);
            assertNotNull(afterBoundary);
            assertFalse("Unexpected bigram leak across sentence boundary",
                    afterBoundary.stream().anyMatch(info -> "утро".equals(info.mWord)));
        });
    }

    @Test public void englishDictionaryRecognizesCommonWordsAndPredictsContinuation()
            throws Exception {
        checkDictionary(R.raw.main_en, Locale.US, "hello", "thank", "you");
    }

    @Test public void englishBaselineCoversModernWordsShortcutsAndApostrophes()
            throws Exception {
        withDictionary(R.raw.main_en, Locale.US, dictionary -> {
            assertKnown(dictionary, "hello", "chatbot", "don't", "can't", "I'm", "thank");
            assertTopPrediction(dictionary, List.of("thank"), "you");
            var afterBoundary = dictionary.getSuggestions(
                    new ComposedData(new InputPointers(1), false, ""),
                    NgramContext.BEGINNING_OF_SENTENCE,
                    0, new SettingsValuesForSuggestion(false), 0, 1f, null);
            assertNotNull(afterBoundary);
        });
    }

    private interface DictionaryCheck {
        void run(BinaryDictionary dictionary) throws Exception;
    }

    private static void withDictionary(int resource, Locale locale, DictionaryCheck check)
            throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        try (AssetFileDescriptor asset = context.getResources().openRawResourceFd(resource)) {
            BinaryDictionary dictionary = new BinaryDictionary(context.getPackageResourcePath(),
                    asset.getStartOffset(), asset.getLength(), true, locale,
                    Dictionary.TYPE_MAIN, false);
            try {
                check.run(dictionary);
            } finally {
                dictionary.close();
            }
        }
    }

    private static void assertKnown(BinaryDictionary dictionary, String... words) {
        for (String word : words) {
            assertTrue("Missing word: " + word, dictionary.getFrequency(word) > 0);
        }
    }

    private static void assertTopPrediction(BinaryDictionary dictionary,
            List<String> previousWords, String expected) {
        NgramContext.WordInfo[] infos = new NgramContext.WordInfo[previousWords.size()];
        for (int i = 0; i < previousWords.size(); i++) {
            infos[i] = new NgramContext.WordInfo(previousWords.get(i));
        }
        var predictions = dictionary.getSuggestions(
                new ComposedData(new InputPointers(1), false, ""),
                new NgramContext(infos),
                0, new SettingsValuesForSuggestion(false), 0, 1f, null);
        assertNotNull(predictions);
        assertTrue(previousWords + " → " + expected + ": " + predictions,
                predictions.stream()
                        .sorted(Comparator.comparingInt((SuggestedWords.SuggestedWordInfo info) -> info.mScore)
                                .reversed().thenComparingInt(info -> info.mCodePointCount)
                                .thenComparing(info -> info.mWord))
                        .limit(3).anyMatch(info -> expected.equals(info.mWord)));
    }

    private static void checkDictionary(int resource, Locale locale, String word,
            String previous, String expected) throws Exception {
        withDictionary(resource, locale, dictionary -> {
            assertKnown(dictionary, word);
            assertTopPrediction(dictionary, List.of(previous), expected);
        });
    }
}
