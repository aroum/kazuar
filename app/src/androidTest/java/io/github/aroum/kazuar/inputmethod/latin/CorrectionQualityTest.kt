// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin

import android.content.Context
import android.text.InputType
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodSubtype
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.aroum.kazuar.inputmethod.event.Event
import io.github.aroum.kazuar.inputmethod.keyboard.Keyboard
import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardId
import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardLayoutSet
import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardTheme
import io.github.aroum.kazuar.inputmethod.latin.common.CoordinateUtils
import io.github.aroum.kazuar.inputmethod.latin.settings.Settings
import io.github.aroum.kazuar.inputmethod.latin.settings.SettingsValuesForSuggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

@RunWith(AndroidJUnit4::class)
class CorrectionQualityTest {
    private data class Case(val split: String, val language: String, val input: String, val expected: String)
    private data class Counts(var cases: Int = 0, var topThree: Int = 0,
        var correctReplacements: Int = 0, var falseReplacements: Int = 0)

    @Test fun reportTypingQualityByLanguageLevelAndSplit() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val cases = ArrayList<Case>()
        val tab = Pattern.compile("\t")
        BufferedReader(InputStreamReader(instrumentation.context.assets.open("correction-cases.tsv"),
            Charsets.UTF_8)).use { reader ->
            reader.readLine()
            while (true) {
                val line = reader.readLine() ?: break
                val columns = tab.split(line)
                cases.add(Case(columns[0], columns[1], columns[2], columns[3]))
            }
        }
        assertEquals(5000, cases.size)
        Settings.init(context)
        RichInputMethodManager.init(context)
        val thresholds = context.resources.getStringArray(R.array.auto_correction_threshold_values)
        assertEquals(3, thresholds.size)
        for (language in arrayOf("en", "ru")) {
            val locale = if (language == "en") Locale.US else Locale.forLanguageTag(language)
            val keyboard = keyboard(context, locale, language)
            val dictionaries = DictionaryFacilitatorImpl()
            try {
                dictionaries.resetDictionaries(context, locale, false, false, false, null, "", null)
                dictionaries.waitForLoadingMainDictionaries(15, TimeUnit.SECONDS)
                assertTrue("Main dictionary missing for $locale", dictionaries.hasAtLeastOneInitializedMainDictionary())
                val suggest = Suggest(dictionaries)
                for ((level, threshold) in thresholds.withIndex()) {
                    suggest.setAutoCorrectionThreshold(threshold.toFloat())
                    val counts = mutableMapOf<Pair<String, Boolean>, Counts>()
                    for (case in cases) {
                        if (case.language != language) continue
                        val result = suggestions(suggest, keyboard, case.input)
                        val typo = case.input != case.expected
                        val tally = counts.getOrPut(case.split to typo) { Counts() }
                        val replacement = if (result.mWillAutoCorrect) result.getWord(1) else null
                        tally.cases++
                        if ((0 until minOf(3, result.size())).any { result.getWord(it) == case.expected }) tally.topThree++
                        if (typo && replacement == case.expected) tally.correctReplacements++
                        if (replacement != null && replacement != case.expected) tally.falseReplacements++
                    }
                    for ((sample, tally) in counts) {
                        Log.i("KazuarCorrectionQuality", "locale=$locale level=$level split=${sample.first} " +
                            "typos=${sample.second} cases=${tally.cases} top3=${tally.topThree} " +
                            "correct=${tally.correctReplacements} false=${tally.falseReplacements}")
                    }
                }
            } finally {
                dictionaries.closeDictionaries()
            }
        }
    }

    @Test fun russianSpacingAndYoUseTheRealKeyboardAndDictionary() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val locale = Locale.forLanguageTag("ru")
        Settings.init(context)
        RichInputMethodManager.init(context)
        val keyboard = keyboard(context, locale, "ru")
        val dictionaries = DictionaryFacilitatorImpl()
        try {
            dictionaries.resetDictionaries(context, locale, false, false, false, null, "", null)
            dictionaries.waitForLoadingMainDictionaries(15, TimeUnit.SECONDS)
            assertTrue(dictionaries.hasAtLeastOneInitializedMainDictionary())
            val suggest = Suggest(dictionaries)
            suggest.setAutoCorrectionThreshold(
                context.resources.getStringArray(R.array.auto_correction_threshold_values)[1].toFloat())
            for (word in arrayOf("все", "всё", "еще", "ещё", "ВСЕ", "ВСЁ")) {
                val result = suggestions(suggest, keyboard, word)
                assertEquals(word, result.getWord(0))
                assertTrue("Unexpected replacement of $word", !result.mWillAutoCorrect)
            }
            for (word in arrayOf("приветкак", "приветмкак")) {
                val result = suggestions(suggest, keyboard, word)
                assertTrue("$word: $result",
                    (0 until result.size()).any { result.getWord(it) == "привет как" })
            }
        } finally {
            dictionaries.closeDictionaries()
        }
    }

    private fun suggestions(suggest: Suggest, keyboard: Keyboard, input: String): SuggestedWords {
        val composer = WordComposer()
        val letters = input.codePoints().toArray()
        val coordinates = keyboard.getCoordinates(letters)
        for (i in letters.indices) {
            val code = letters[i]
            composer.applyProcessedEvent(composer.processEvent(Event.createSoftwareKeypressEvent(code, code,
                CoordinateUtils.xFromArray(coordinates, i), CoordinateUtils.yFromArray(coordinates, i), false)))
        }
        var results: SuggestedWords? = null
        suggest.getSuggestedWords(composer, NgramContext.EMPTY_PREV_WORDS_INFO, keyboard,
            SettingsValuesForSuggestion(true), true, SuggestedWords.INPUT_STYLE_TYPING, 0) { results = it }
        return checkNotNull(results)
    }

    private fun keyboard(context: Context, locale: Locale, language: String): Keyboard {
        val editor = EditorInfo().apply {
            packageName = context.packageName
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        }
        Settings.getInstance().loadSettings(context, locale, InputAttributes(editor, false, context.packageName))
        val subtype = RichInputMethodSubtype(InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeLocale(locale.toString()).setSubtypeMode("keyboard").setIsAsciiCapable(language == "en")
            .setSubtypeExtraValue("KeyboardLayoutSet=" + if (language == "en") "qwerty" else "east_slavic").build())
        val themed = ContextThemeWrapper(context, KeyboardTheme.getKeyboardTheme(context).mStyleId)
        return KeyboardLayoutSet.Builder(themed, editor).setSubtype(subtype).setKeyboardGeometry(1080, 480)
            .build().getKeyboard(KeyboardId.ELEMENT_ALPHABET)
    }
}
