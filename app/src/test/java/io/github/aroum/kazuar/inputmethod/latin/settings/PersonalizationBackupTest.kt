// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.content.Context
import android.net.Uri
import io.github.aroum.kazuar.inputmethod.keyboard.TouchCalibration
import io.github.aroum.kazuar.inputmethod.latin.personalization.AppWordUsage
import io.github.aroum.kazuar.inputmethod.latin.personalization.BlockedWords
import io.github.aroum.kazuar.inputmethod.latin.personalization.CorrectionRejections
import io.github.aroum.kazuar.inputmethod.latin.personalization.PendingWords
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PersonalizationBackupTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    @Test fun historyOnlyRestorePreservesSettingsAndHandlesLegacyAndResetStores() {
        val settings = prefs("backup-test-settings")
        settings.edit().putBoolean(Settings.PREF_ADAPT_TOUCH, false)
            .putBoolean(Settings.PREF_KEY_LEARN_WORDS, false).commit()
        val blocked = BlockedWords(prefs(BlockedWords.PREFERENCES_NAME))
        val touch = TouchCalibration(prefs(TouchCalibration.PREFERENCES_NAME))
        blocked.add("keep")
        repeat(12) { touch.observe("en:portrait", 'a'.code, 4, 0, 40, 60) }
        val history = JSONObject().put("format", "kazuar-history").put("version", 1)
            .put("dictionaries", JSONArray())
        val archive = File.createTempFile("history-test", ".zip", context.cacheDir)
        fun restoreHistory() {
            ZipOutputStream(archive.outputStream()).use { zip ->
                val entries = mapOf("history.json" to history.toString(),
                    "settings.json" to "ignored by history-only restore",
                    "dictionary.json" to "ignored by history-only restore")
                for ((name, content) in entries) {
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
            BackupRepository.restore(context, settings, Uri.fromFile(archive), 1006)
            assertEquals(false, settings.getBoolean(Settings.PREF_ADAPT_TOUCH, true))
            assertEquals(false, settings.getBoolean(Settings.PREF_KEY_LEARN_WORDS, true))
        }

        try {
            restoreHistory()
            assertTrue(blocked.contains("keep"))
            assertEquals(6, touch.offsetX("en:portrait", 'a'.code, 60))
            touch.reset()
            history.put("personalization", PersonalizationBackup.export(context))
            repeat(12) { touch.observe("en:portrait", 'a'.code, 4, 0, 40, 60) }
            restoreHistory()
            assertTrue(blocked.contains("keep"))
            assertEquals(0, touch.offsetX("en:portrait", 'a'.code, 60))
        } finally {
            archive.delete()
        }
    }

    @Test fun restoresLearningRejectionsUsageAndNormalizedTouchOffsetsWithoutDoubling() {
        val locale = Locale.US
        val pending = PendingWords(prefs(PendingWords.PREFERENCES_NAME))
        val usage = AppWordUsage(prefs(AppWordUsage.PREFERENCES_NAME))
        val rejections = CorrectionRejections(prefs(CorrectionRejections.PREFERENCES_NAME))
        val touch = TouchCalibration(prefs(TouchCalibration.PREFERENCES_NAME))
        pending.confirm(locale, "newword", 100, false)
        usage.record(locale, "com.example", "hello", 100)
        rejections.record(locale, "helo", "hello", 100)
        repeat(12) { touch.observe("en:portrait", 'h'.code, 4, -3, 40, 60) }

        val snapshot = PersonalizationBackup.validate(JSONObject(PersonalizationBackup.export(context).toString()))
        snapshot.keys.forEach { prefs(it).edit().clear().commit() }
        repeat(2) { PersonalizationBackup.restore(context, snapshot) }

        assertTrue(pending.confirm(locale, "newword", 101, false))
        assertEquals(10_000, usage.bonus(locale, "com.example", "hello", 100))
        assertEquals(1, rejections.getCount(locale, "helo", "hello", 100))
        assertEquals(6, touch.offsetX("en:portrait", 'h'.code, 60))
        assertEquals(-4, touch.offsetY("en:portrait", 'h'.code, 80))
    }

    @Test fun blockedWordsAreNormalizedAndRestored() {
        val words = BlockedWords(prefs(BlockedWords.PREFERENCES_NAME))
        val generation = BlockedWords.generation()
        assertTrue(words.add("  ПРИВЕТ  "))
        assertTrue(words.contains("Привет"))
        assertTrue(BlockedWords.generation() > generation)

        val snapshot = PersonalizationBackup.validate(PersonalizationBackup.export(context))
        words.remove("привет")
        assertEquals(emptySet<String>(), words.words())
        PersonalizationBackup.restore(context, snapshot)
        assertTrue(words.contains("привет"))
    }

    @Test fun rejectsUnknownStoresAndOutOfRangeProfiles() {
        fun snapshot(name: String, value: Long) = JSONObject().put("version", 1)
            .put("stores", JSONObject().put(name, JSONObject().put("en:104", value)))
        assertThrows(IllegalArgumentException::class.java) {
            PersonalizationBackup.validate(snapshot("other_preferences", 100))
        }
        assertThrows(IllegalArgumentException::class.java) {
            PersonalizationBackup.validate(snapshot(TouchCalibration.PREFERENCES_NAME, Long.MAX_VALUE))
        }
    }

    @Test fun interruptedRestoreRecoversPreviousPersonalization() {
        val main = prefs("journal-test")
        val pending = prefs(PendingWords.PREFERENCES_NAME)
        pending.edit().putLong("en-US:word", 100).commit()
        val root = File(context.filesDir, "restore-test-personalization").apply { mkdirs() }
        BackupRestoreJournal.begin(root, main, emptySet(), emptyList(), emptyList(),
            PersonalizationBackup.export(context))
        pending.edit().clear().commit()
        BackupRestoreJournal.recover(context, main)
        assertEquals(100L, pending.getLong("en-US:word", 0))
    }
}
