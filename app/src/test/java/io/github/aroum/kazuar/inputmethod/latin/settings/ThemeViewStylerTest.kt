// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.ContextThemeWrapper
import android.widget.CheckBox
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.appbar.MaterialToolbar
import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardTheme
import io.github.aroum.kazuar.inputmethod.keyboard.internal.CustomThemeHelper
import io.github.aroum.kazuar.inputmethod.latin.R
import io.github.aroum.kazuar.inputmethod.latin.suggestions.SuggestionStripView
import io.github.aroum.kazuar.inputmethod.latin.utils.DeviceProtectedUtils
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class ThemeViewStylerTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun selectTheme(accent: String) {
        val source = context.resources.openRawResource(R.raw.gruvbox_ansi).use { it.readAllBytes().toString(Charsets.UTF_8) }
        val theme = JSONObject(source).apply {
            remove("light")
            getJSONObject("dark").put("bright_blue", accent)
        }
        DeviceProtectedUtils.getSharedPreferences(context).edit()
            .putString("pref_custom_theme_json", theme.toString()).commit()
        KeyboardTheme.saveKeyboardThemeId(KeyboardTheme.THEME_ID_CUSTOM,
            DeviceProtectedUtils.getSharedPreferences(context))
        CustomThemeHelper.clearCache()
    }

    @Test fun menuIconsAndTextFollowTheSelectedPaletteWithoutRewritingTitlesOnEveryLayout() {
        selectTheme("#123456")
        val themed = ContextThemeWrapper(context, R.style.platformActivityThemeDark)
        val root = LinearLayout(themed)
        val label = TextView(themed)
        val toolbar = MaterialToolbar(themed)
        val item = toolbar.menu.add("Action").setIcon(R.drawable.ic_theme_clipboard)
        val toggle = com.google.android.material.materialswitch.MaterialSwitch(themed)
        root.addView(label); root.addView(toolbar); root.addView(toggle)
        ThemeViewStyler.apply(root)
        assertEquals(CustomThemeHelper.getActiveThemeColors(themed).menuText, label.currentTextColor)
        assertEquals(CustomThemeHelper.getActiveThemeColors(themed).menuText, item.iconTintList!!.defaultColor)
        val title = item.title
        val track = toggle.trackDrawable
        ThemeViewStyler.apply(root)
        assertSame(title, item.title)
        assertSame(track, toggle.trackDrawable)
        val icon = android.widget.ImageView(themed).apply { setImageResource(R.drawable.ic_theme_clipboard) }
        root.addView(icon)
        ThemeViewStyler.apply(root)
        assertEquals(Color.parseColor("#123456"), icon.imageTintList!!.defaultColor)
        selectTheme("#ab3456")
        ThemeViewStyler.apply(root)
        assertEquals(Color.parseColor("#ab3456"), icon.imageTintList!!.defaultColor)
    }

    @Test fun menuRowsKeepTheSelectedFontAfterARebindWithoutLayout() {
        val themed = ContextThemeWrapper(context, R.style.platformActivityThemeDark)
        val menu = LinearLayout(themed)
        val heading = TextView(themed).apply { typeface = Typeface.DEFAULT_BOLD }
        val toggle = CheckBox(themed).apply { typeface = Typeface.SERIF }
        val dependent = TextView(themed).apply { isEnabled = false }
        menu.addView(heading)
        menu.addView(toggle)
        menu.addView(dependent)
        val prefs = DeviceProtectedUtils.getSharedPreferences(themed)
        prefs.edit().putString(CustomFontStore.PREF_FONT, CustomFontStore.MONOSPACE).commit()
        val stop = FontViewStyler.watch(menu)
        try {
            // Simulate preference binding or a delayed text appearance applying its own font.
            toggle.typeface = Typeface.SERIF
            dependent.typeface = Typeface.SANS_SERIF
            menu.viewTreeObserver.dispatchOnPreDraw()
            assertEquals(Typeface.MONOSPACE, toggle.typeface)
            assertEquals(Typeface.MONOSPACE, dependent.typeface)
            assertEquals(Typeface.create(Typeface.MONOSPACE, Typeface.DEFAULT_BOLD.style), heading.typeface)
            prefs.edit().remove(CustomFontStore.PREF_FONT).commit()
            menu.viewTreeObserver.dispatchOnPreDraw()
            assertEquals(Typeface.SERIF, toggle.typeface)
            assertEquals(Typeface.DEFAULT_BOLD, heading.typeface)
        } finally {
            stop.run()
        }
    }

    @Test fun incognitoAndClipboardUseTheThemeForeground() {
        selectTheme("#123456")
        val themed = ContextThemeWrapper(context, R.style.KeyboardTheme_LXX_Dark)
        val strip = SuggestionStripView(themed, null)
        val expected = CustomThemeHelper.getActiveThemeColors(themed).keyTextColor
        for (id in listOf(R.id.suggestions_strip_other_key, R.id.suggestions_strip_clipboard_key)) {
            val icon = strip.findViewById<ImageButton>(id)
            assertNotNull(icon.drawable)
            assertEquals(expected, icon.imageTintList!!.defaultColor)
        }
    }
}
