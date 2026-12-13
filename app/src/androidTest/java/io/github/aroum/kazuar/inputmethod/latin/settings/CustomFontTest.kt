// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.graphics.Paint
import android.graphics.Typeface
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.aroum.android.common.BackupStreams
import io.github.aroum.kazuar.inputmethod.latin.utils.DeviceProtectedUtils
import io.github.aroum.kazuar.inputmethod.latin.utils.TypefaceUtils
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream

@RunWith(AndroidJUnit4::class)
class CustomFontTest {
    @Test fun nerdFontGlyphsAndSelectionSurvivePortableRestore() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = DeviceProtectedUtils.getSharedPreferences(context)
        val original = prefs.all
        val bytes = instrumentation.context.assets.open("pua-test.ttf").use {
            BackupStreams.readBounded(it, CustomFontStore.MAX_FONT_BYTES)
        }
        var prepared: Map<String, Any>? = null
        try {
            CustomFontStore.importFont(context, prefs, ByteArrayInputStream(bytes), "PUA test.ttf")
            val selected = prefs.getString(CustomFontStore.PREF_FONT, null)!!
            val typeface = CustomFontStore.resolve(context, Typeface.DEFAULT)
            val paint = Paint().apply { this.typeface = typeface; textSize = 50f }
            assertTrue(paint.hasGlyph("\uF013"))
            assertTrue(paint.hasGlyph(String(Character.toChars(0xF0001))))
            assertEquals(paint.measureText("A"), paint.measureText("\uF013"), 0.01f)
            val width = TypefaceUtils.getReferenceCharWidth(paint)
            paint.typeface = Typeface.DEFAULT
            assertNotEquals(width, TypefaceUtils.getReferenceCharWidth(paint), 0.01f)
            paint.typeface = typeface
            assertEquals(width, TypefaceUtils.getReferenceCharWidth(paint), 0.01f)
            val portable = BackupSettingsCodec.encode(prefs.all)
                .put("fonts", CustomFontStore.exportFonts(context, prefs.all))
            // A fresh installation has neither local preferences nor the original font file.
            prefs.edit().remove(CustomFontStore.PREF_FONT).remove(CustomFontStore.PREF_FONTS).commit()
            File(context.createDeviceProtectedStorageContext().filesDir, "custom-fonts/$selected").delete()
            val incoming = JSONObject(portable.toString())
            prepared = CustomFontStore.prepareSettings(context, BackupSettingsCodec.decode(incoming), incoming.getJSONArray("fonts"))
            BackupRepository.writePreferences(prefs, prepared)
            assertEquals(selected, prefs.getString(CustomFontStore.PREF_FONT, null))
            FileInputStream(File(context.createDeviceProtectedStorageContext().filesDir,
                "custom-fonts/$selected")).use { restored ->
                assertArrayEquals(bytes, BackupStreams.readBounded(restored, CustomFontStore.MAX_FONT_BYTES))
            }
            instrumentation.runOnMainSync {
                val view = TextView(context)
                val default = view.typeface
                FontViewStyler.apply(view)
                assertEquals(CustomFontStore.resolve(context, Typeface.DEFAULT), view.typeface)
                CustomFontStore.remove(prefs, selected)
                FontViewStyler.apply(view)
                assertEquals(default, view.typeface)
            }
            CustomFontStore.importFont(context, prefs, ByteArrayInputStream(bytes), "PUA test.ttf")
            val before = prefs.all
            try {
                val corrupt = ByteArray(44)
                corrupt[1] = 1
                CustomFontStore.importFont(context, prefs, ByteArrayInputStream(corrupt), "broken.ttf")
                fail("Corrupt TTF was accepted")
            } catch (_: Exception) { }
            assertEquals(before, prefs.all)
        } finally {
            prepared?.let { CustomFontStore.releasePrepared(it) }
            BackupRepository.writePreferences(prefs, original, clear = true)
        }
    }
}
