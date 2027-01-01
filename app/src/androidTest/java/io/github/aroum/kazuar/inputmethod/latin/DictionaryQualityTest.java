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

import java.util.Locale;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class DictionaryQualityTest {
    @Test public void russianDictionaryRecognizesCommonWordsAndPredictsContinuation()
            throws Exception {
        checkDictionary(R.raw.main_ru, Locale.forLanguageTag("ru"), "привет", "доброе", "утро");
    }

    @Test public void englishDictionaryRecognizesCommonWordsAndPredictsContinuation()
            throws Exception {
        checkDictionary(R.raw.main_en, Locale.US, "hello", "thank", "you");
    }

    private static void checkDictionary(int resource, Locale locale, String word,
            String previous, String expected) throws Exception {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        try (AssetFileDescriptor asset = context.getResources().openRawResourceFd(resource)) {
            BinaryDictionary dictionary = new BinaryDictionary(context.getPackageResourcePath(),
                    asset.getStartOffset(), asset.getLength(), true, locale,
                    Dictionary.TYPE_MAIN, false);
            try {
                assertTrue("Missing word: " + word, dictionary.getFrequency(word) > 0);
                var predictions = dictionary.getSuggestions(
                        new ComposedData(new InputPointers(1), false, ""),
                        new NgramContext(new NgramContext.WordInfo(previous)),
                        0, new SettingsValuesForSuggestion(false), 0, 1f, null);
                assertNotNull(predictions);
                assertTrue(previous + " → " + expected + ": " + predictions,
                        predictions.stream().limit(3).anyMatch(info -> expected.equals(info.mWord)));
            } finally {
                dictionary.close();
            }
        }
    }
}
