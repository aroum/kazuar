// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin

import android.content.Context
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.aroum.kazuar.inputmethod.keyboard.TouchCalibration
import io.github.aroum.kazuar.inputmethod.latin.common.ComposedData
import io.github.aroum.kazuar.inputmethod.latin.common.InputPointers
import io.github.aroum.kazuar.inputmethod.latin.personalization.AppWordUsage
import io.github.aroum.kazuar.inputmethod.latin.personalization.BlockedWords
import io.github.aroum.kazuar.inputmethod.latin.personalization.CorrectionRejections
import io.github.aroum.kazuar.inputmethod.latin.personalization.PendingWords
import io.github.aroum.kazuar.inputmethod.latin.personalization.PersonalizationHelper
import io.github.aroum.kazuar.inputmethod.latin.personalization.UserHistoryDictionary
import io.github.aroum.kazuar.inputmethod.latin.settings.BackupRepository
import io.github.aroum.kazuar.inputmethod.latin.settings.BackupRestoreJournal
import io.github.aroum.kazuar.inputmethod.latin.settings.LearnedWordsEditor
import io.github.aroum.kazuar.inputmethod.latin.settings.PersonalizationBackup
import io.github.aroum.kazuar.inputmethod.latin.settings.Settings
import io.github.aroum.kazuar.inputmethod.latin.settings.SettingsValuesForSuggestion
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Locale
import java.util.zip.ZipFile

/** End-to-end Android verification of personalization state, undo, app switch, and backup transfer. */
@RunWith(AndroidJUnit4::class)
class PersonalizationFlowTest {
    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Before
    fun clearPersonalizationStores() {
        listOf(
            PendingWords.PREFERENCES_NAME,
            AppWordUsage.PREFERENCES_NAME,
            CorrectionRejections.PREFERENCES_NAME,
            BlockedWords.PREFERENCES_NAME,
            TouchCalibration.PREFERENCES_NAME
        ).forEach { prefs(it).edit().clear().commit() }
    }

    @Test
    fun typingUndoAppSwitchAndIdempotentRestoreWorkEndToEnd() {
        val ru = Locale.forLanguageTag("ru")
        val en = Locale.US

        // 1. Learn a word across two distinct inputs (duplicate timestamp ignored).
        val pending = PendingWords(prefs(PendingWords.PREFERENCES_NAME))
        assertFalse(pending.confirm(ru, "нейронка", 100, false))
        assertFalse(pending.confirm(ru, "нейронка", 100, false))
        assertTrue(pending.confirm(ru, "нейронка", 101, false))
        // Keep one word pending across backup/restore transfer.
        assertFalse(pending.confirm(en, "pendingword", 200, false))

        // 2. Adaptive undo suppresses only the rejected pair and decays over time.
        val rejections = CorrectionRejections(prefs(CorrectionRejections.PREFERENCES_NAME))
        rejections.record(ru, "щас", "сейчас", 100)
        rejections.record(ru, "щас", "сейчас", 101)
        assertEquals(2, rejections.getCount(ru, "щас", "сейчас", 101))
        assertEquals(0, rejections.getCount(ru, "щас", "час", 101))
        assertEquals(1, rejections.getCount(ru, "щас", "сейчас", 101 + 14L * 86_400))
        assertEquals(0, rejections.getCount(ru, "щас", "сейчас", 101 + 28L * 86_400))

        // 3. Per-app ranking is bounded and isolated when switching apps.
        val usage = AppWordUsage(prefs(AppWordUsage.PREFERENCES_NAME))
        repeat(10) { usage.record(en, "com.example.mail", "proposal", 100) }
        assertEquals(40_000, usage.bonus(en, "com.example.mail", "proposal", 100))
        assertEquals(0, usage.bonus(en, "com.example.chat", "proposal", 100))
        assertEquals(0, usage.bonus(en, null, "proposal", 100))

        // 4. Block and normalize a word.
        val blocked = BlockedWords(prefs(BlockedWords.PREFERENCES_NAME))
        assertTrue(blocked.add("  Заблокировать  "))
        assertTrue(blocked.contains("заблокировать"))

        // 5. Learn normalized touch offset on 40x60 key.
        val touch = TouchCalibration(prefs(TouchCalibration.PREFERENCES_NAME))
        repeat(12) { touch.observe("ru:portrait", 'п'.code, 4, -3, 40, 60) }
        assertEquals(6, touch.offsetX("ru:portrait", 'п'.code, 60))
        assertEquals(-4, touch.offsetY("ru:portrait", 'п'.code, 80))

        // 6. Export, simulate device transfer/clear, restore twice (idempotency).
        val exported = JSONObject(PersonalizationBackup.export(context).toString())
        val snapshot = PersonalizationBackup.validate(exported)
        clearPersonalizationStores()
        repeat(2) { PersonalizationBackup.restore(context, snapshot) }

        assertTrue(PendingWords(prefs(PendingWords.PREFERENCES_NAME))
            .confirm(en, "pendingword", 201, false))
        assertEquals(2, CorrectionRejections(prefs(CorrectionRejections.PREFERENCES_NAME))
            .getCount(ru, "щас", "сейчас", 101))
        assertEquals(40_000, AppWordUsage(prefs(AppWordUsage.PREFERENCES_NAME))
            .bonus(en, "com.example.mail", "proposal", 100))
        assertTrue(BlockedWords(prefs(BlockedWords.PREFERENCES_NAME))
            .contains("заблокировать"))
        val restoredTouch = TouchCalibration(prefs(TouchCalibration.PREFERENCES_NAME))
        assertEquals(6, restoredTouch.offsetX("ru:portrait", 'п'.code, 60))
        assertEquals(-4, restoredTouch.offsetY("ru:portrait", 'п'.code, 80))
    }

    @Test
    fun interruptedRestoreKeepsHistoryFlushedAfterAnOlderJournalWasWritten() {
        val locale = Locale.forLanguageTag("qab")
        val word = "interruptedrestoreword"
        val name = UserHistoryDictionary.NAME + ".qab.dict"
        val live = File(context.filesDir, name)
        val installedName = UserHistoryDictionary.NAME + ".qac.dict"
        val installed = File(context.filesDir, installedName)
        val settings = prefs("test-interrupted-history-restore")
        val root = File.createTempFile("restore-test-history-", "", context.filesDir)
        assertTrue(root.delete() && root.mkdir())
        val history = PersonalizationHelper.getUserHistoryDictionary(context, locale, null)
        try {
            assertFalse(live.exists())
            UserHistoryDictionary.addToDictionary(history, NgramContext.EMPTY_PREV_WORDS_INFO,
                word, true, (System.currentTimeMillis() / 1000).toInt())
            assertTrue(LearnedWordsEditor.words(context, locale).contains(word))

            // Older versions recorded the file list before flushing in-memory history.
            assertTrue(File(root, "new/" + name).mkdirs())
            val staged = File(root, "new/" + installedName)
            assertTrue(staged.mkdir())
            BackupRestoreJournal.begin(root, settings, emptySet(), emptyList(),
                listOf(name, installedName))
            assertTrue(history.flushSync())
            history.closeSync()
            assertTrue(live.exists())
            assertTrue(staged.renameTo(installed))

            BackupRestoreJournal.recover(context, settings)

            assertTrue("Recovery must keep the original dictionary", live.exists())
            assertTrue(LearnedWordsEditor.words(context, locale).contains(word))
            assertFalse(installed.exists())
            assertFalse(root.exists())
        } finally {
            history.closeSync()
            live.deleteRecursively()
            installed.deleteRecursively()
            root.deleteRecursively()
        }
    }

    @Test
    fun fullArchiveRestoresNativeHistorySettingsAndPersonalization() {
        val locale = Locale.forLanguageTag("qaa")
        val word = "archiveword"
        val continuation = "archivecontinuation"
        val settings = prefs("test-full-archive-settings")
        val toggles = listOf(Settings.PREF_KEY_LEARN_WORDS, Settings.PREF_KEY_USE_PERSONALIZED_DICTS,
            Settings.PREF_ADAPT_TOUCH)
        fun setToggles(enabled: Boolean) {
            val editor = settings.edit()
            toggles.forEach { editor.putBoolean(it, enabled) }
            assertTrue(editor.commit())
        }
        val archive = File.createTempFile("kazuar-full-archive-", ".zip", context.cacheDir)
        val blocked = BlockedWords(prefs(BlockedWords.PREFERENCES_NAME))
        val afterWord = NgramContext(NgramContext.WordInfo(word))
        fun dictionary() = PersonalizationHelper.getUserHistoryDictionary(context, locale, null)
        fun predictions() = dictionary().getSuggestions(
            ComposedData(InputPointers(1), false, ""), afterWord, 0,
            SettingsValuesForSuggestion(false), 0, 1f, null
        ).orEmpty().map { it.mWord to it.mScore }
        try {
            setToggles(false)
            assertTrue(blocked.add("blockedfixture"))
            val history = dictionary()
            val timestamp = (System.currentTimeMillis() / 1000).toInt()
            UserHistoryDictionary.addToDictionary(history, NgramContext.EMPTY_PREV_WORDS_INFO,
                word, true, timestamp)
            repeat(3) {
                UserHistoryDictionary.addToDictionary(history, afterWord, continuation, true, timestamp)
            }
            assertTrue(LearnedWordsEditor.words(context, locale).contains(word))
            BackupRepository.export(context, settings, Uri.fromFile(archive), 1007)
            ZipFile(archive).use { zip ->
                val json = zip.getInputStream(zip.getEntry("history.json")).use { input ->
                    java.io.BufferedReader(java.io.InputStreamReader(input, Charsets.UTF_8)).readLine()
                }
                assertTrue("Missing native word in exported history", json.contains(word))
            }

            val beforeRestore = predictions()
            assertTrue(beforeRestore.any { it.first == continuation })
            LearnedWordsEditor.edit(context, locale, word, null)
            assertFalse(LearnedWordsEditor.words(context, locale).contains(word))
            blocked.remove("blockedfixture")
            setToggles(true)

            BackupRepository.restore(context, settings, Uri.fromFile(archive), 1008)
            assertTrue(LearnedWordsEditor.words(context, locale).contains(word))
            val restoredWord = dictionary().wordPropertiesForSyncing.first { it.mWord == word }
            assertTrue(restoredWord.mNgrams.orEmpty().any {
                it.mTargetWord.mWord == continuation && it.mTargetWord.mProbabilityInfo.mCount == 3
            })
            assertEquals(beforeRestore, predictions())
            assertTrue(blocked.contains("blockedfixture"))
            toggles.forEach { assertFalse(it, settings.getBoolean(it, true)) }
        } finally {
            LearnedWordsEditor.edit(context, locale, continuation, null)
            LearnedWordsEditor.edit(context, locale, word, null)
            dictionary().flushSync()
            archive.delete()
        }
    }
}
