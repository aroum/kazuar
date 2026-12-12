// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class CustomFontStoreTest {
    private val id = "a".repeat(64) + ".ttf"

    @Test fun selectionAndFontNamesSurviveTypedSettingsAndJournalCodec() {
        val entries = listOf(CustomFontStore.Entry(id, "My Nerd Font.ttf"))
        val values = mapOf(CustomFontStore.PREF_FONT to id,
            CustomFontStore.PREF_FONTS to CustomFontStore.manifest(entries))
        val decoded = BackupSettingsCodec.decode(BackupSettingsCodec.encode(values))
        assertEquals(values, decoded)
        assertEquals(entries, CustomFontStore.parseManifest(decoded[CustomFontStore.PREF_FONTS] as String))
    }

    @Test(expected = IllegalArgumentException::class)
    fun manifestCannotReferenceExternalFiles() {
        CustomFontStore.parseManifest("""[{"id":"../../outside.ttf","name":"unsafe"}]""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun duplicateManifestEntriesAreRejected() {
        CustomFontStore.parseManifest(CustomFontStore.manifest(List(2) { CustomFontStore.Entry(id, "font") }))
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingFontPayloadCannotCreateDanglingSelection() {
        CustomFontStore.prepareSettings(RuntimeEnvironment.getApplication(), mapOf(
            CustomFontStore.PREF_FONT to id,
            CustomFontStore.PREF_FONTS to CustomFontStore.manifest(listOf(CustomFontStore.Entry(id, "font")))), null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun missingSelectionIsRejectedEvenWithEmptyManifest() {
        CustomFontStore.prepareSettings(RuntimeEnvironment.getApplication(), mapOf(CustomFontStore.PREF_FONT to id), null)
    }

    @Test(expected = IllegalArgumentException::class)
    fun unlistedFontPayloadIsRejected() {
        CustomFontStore.prepareSettings(RuntimeEnvironment.getApplication(), emptyMap(),
            JSONArray().put(JSONObject().put("id", id).put("data", "AA==")))
    }

    @Test fun oldBackupsAndBuiltInFontChoicesNeedNoFiles() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(emptyMap<String, Any>(), CustomFontStore.prepareSettings(context, emptyMap(), null))
        for (font in listOf(CustomFontStore.SYSTEM, CustomFontStore.MONOSPACE)) {
            val values = mapOf(CustomFontStore.PREF_FONT to font)
            assertEquals(values, CustomFontStore.prepareSettings(context, values, JSONArray()))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun oversizedInputIsRejectedBeforeFontParsing() {
        CustomFontStore.extension(ByteArray(CustomFontStore.MAX_FONT_BYTES + 1))
    }
}
