// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.keyboard

import android.content.Context
import android.graphics.Color
import io.github.aroum.kazuar.inputmethod.keyboard.internal.AnsiThemePalette
import io.github.aroum.kazuar.inputmethod.latin.R
import io.github.aroum.android.common.ThemeJson
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class AnsiThemePaletteTest {
    private fun theme(): JSONObject {
        val context: Context = RuntimeEnvironment.getApplication()
        val source = context.resources.openRawResource(R.raw.gruvbox_ansi).use { it.readAllBytes().toString(Charsets.UTF_8) }
        return AnsiThemePalette.validate(source)
    }

    @Test fun droidulatorPalettesPreserveExistingGruvboxColors() {
        for (dark in listOf(false, true)) {
            val colors = AnsiThemePalette.select(theme(), dark).resolve()
            val actual = listOf(colors.keyboardBackground, colors.keyBackground, colors.keyBackgroundPressed,
                colors.keyTextColor, colors.functionalKeyBackground, colors.functionalKeyTextColor,
                colors.keyHintColor, colors.keyDoubleTapHintColor, colors.menuSecondaryText, colors.menuAccent)
            val expected = if (dark) listOf("#282828", "#3c3836", "#504945", "#ebdbb2", "#32302f",
                "#d5c4a1", "#458588", "#fabd2f", "#bdae93", "#83a598")
            else listOf("#fbf1c7", "#ebdbb2", "#d5c4a1", "#282828", "#d5c4a1",
                "#3c3836", "#458588", "#b57614", "#665c54", "#076678")
            assertEquals(expected.map(Color::parseColor), actual)
        }
    }

    @Test fun aMonochromePaletteCannotLeakAnyBuiltInRgbColor() {
        for (dark in listOf(false, true)) {
            val mode = JSONObject()
            for (slot in ThemeJson.ANSI_SLOTS) mode.put(slot, "#334455")
            val root = JSONObject().put(if (dark) "dark" else "light", mode)
            val colors = AnsiThemePalette.select(root, dark).resolve()
            for (field in colors.javaClass.fields) {
                if (field.type == Int::class.javaPrimitiveType)
                    assertEquals(field.name, Color.parseColor("#334455"), field.getInt(colors))
            }
        }
    }

    @Test fun singleModePaletteWorksInEitherSystemMode() {
        val root = theme().apply { remove("light"); remove("name") }
        AnsiThemePalette.validate(root.toString())
        assertTrue(AnsiThemePalette.select(root, false).dark)
        assertTrue(AnsiThemePalette.select(root, true).dark)
    }

    @Test(expected = IllegalArgumentException::class)
    fun oldRoleBasedThemeIsRejected() {
        AnsiThemePalette.validate("""{"dark":{"keyboard_background":"#282828"}}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun additionalPaletteColorsAreRejected() {
        val root = theme()
        root.getJSONObject("dark").put("surface", "#123456")
        AnsiThemePalette.validate(root.toString())
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonHexColorIsRejected() {
        val root = theme()
        root.getJSONObject("light").put("red", "red")
        AnsiThemePalette.validate(root.toString())
    }

    @Test fun allAnsiFallbackResourcesMatchTheJsonSource() {
        val context: Context = RuntimeEnvironment.getApplication()
        val source = theme()
        for (mode in listOf("dark", "light")) for (slot in ThemeJson.ANSI_SLOTS) {
            val id = context.resources.getIdentifier("ansi_${mode}_$slot", "color", context.packageName)
            assertTrue(id != 0)
            assertEquals(Color.parseColor(source.getJSONObject(mode).getString(slot)), context.getColor(id))
        }
    }
}
