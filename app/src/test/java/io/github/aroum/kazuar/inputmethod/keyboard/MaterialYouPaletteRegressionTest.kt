// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.keyboard

import android.content.Context
import android.content.res.Configuration
import io.github.aroum.kazuar.inputmethod.keyboard.internal.CustomThemeHelper
import io.github.aroum.kazuar.inputmethod.keyboard.internal.MaterialYouThemeHelper
import io.github.aroum.kazuar.inputmethod.latin.utils.DeviceProtectedUtils
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class MaterialYouPaletteRegressionTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test fun lightAndDarkKeepAllOriginalSystemColorBindings() {
        for (dark in listOf(false, true)) {
            val id = if (dark) KeyboardTheme.THEME_ID_MATERIAL_YOU_DARK else KeyboardTheme.THEME_ID_MATERIAL_YOU_LIGHT
            val colors = MaterialYouThemeHelper.getThemeColors(context, id)!!
            val actual = listOf(colors.keyboardBackground, colors.keyBackground, colors.keyBackgroundPressed,
                colors.keyTextColor, colors.functionalKeyBackground, colors.functionalKeyBackgroundPressed,
                colors.functionalKeyTextColor, colors.keyHintColor, colors.keyDoubleTapHintColor, colors.keyBorderColor)
            val resources = if (dark) listOf(android.R.color.system_neutral1_900, android.R.color.system_neutral1_800,
                android.R.color.system_neutral1_700, android.R.color.system_neutral1_10, android.R.color.system_accent1_700,
                android.R.color.system_accent1_600, android.R.color.system_accent1_100, android.R.color.system_neutral2_300,
                android.R.color.system_accent1_300, android.R.color.system_neutral2_700)
            else listOf(android.R.color.system_neutral1_10, android.R.color.system_neutral1_100,
                android.R.color.system_neutral1_200, android.R.color.system_neutral1_900, android.R.color.system_accent1_200,
                android.R.color.system_accent1_300, android.R.color.system_accent1_900, android.R.color.system_neutral2_600,
                android.R.color.system_accent1_700, android.R.color.system_neutral2_300)
            assertEquals(resources.map(context::getColor), actual)
            assertEquals(colors.functionalKeyBackground, colors.actionKeyBackground)
            assertEquals(context.getColor(android.R.color.system_neutral1_1000), colors.overlayColor)
            assertEquals(dark, colors.isDark)
        }
    }

    @Test fun automaticMaterialYouTracksSystemModeAndIgnoresCustomAnsiSelection() {
        val prefs = DeviceProtectedUtils.getSharedPreferences(context)
        prefs.edit().putString("pref_custom_theme_json", "{\"dark\":{}}").commit()
        KeyboardTheme.saveKeyboardThemeId(KeyboardTheme.THEME_ID_MATERIAL_YOU_AUTO_BORDER, prefs)
        for (night in listOf(Configuration.UI_MODE_NIGHT_NO, Configuration.UI_MODE_NIGHT_YES)) {
            val config = Configuration(context.resources.configuration).apply {
                uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
            }
            val modeContext = context.createConfigurationContext(config)
            val colors = CustomThemeHelper.getActiveThemeColors(modeContext)
            val expected = modeContext.getColor(if (night == Configuration.UI_MODE_NIGHT_YES)
                android.R.color.system_neutral1_900 else android.R.color.system_neutral1_10)
            assertEquals(expected, colors.keyboardBackground)
            assertEquals(colors.keyTextColor, colors.menuText)
            assertEquals(night == Configuration.UI_MODE_NIGHT_YES, colors.isDark)
        }
    }
}
