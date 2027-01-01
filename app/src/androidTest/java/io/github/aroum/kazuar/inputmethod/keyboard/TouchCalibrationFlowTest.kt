// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.keyboard

import android.content.Context
import android.graphics.Rect
import android.text.InputType
import android.view.ContextThemeWrapper
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodSubtype
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.aroum.kazuar.inputmethod.latin.InputAttributes
import io.github.aroum.kazuar.inputmethod.latin.RichInputMethodManager
import io.github.aroum.kazuar.inputmethod.latin.RichInputMethodSubtype
import io.github.aroum.kazuar.inputmethod.latin.common.ComposedData
import io.github.aroum.kazuar.inputmethod.latin.common.InputPointers
import io.github.aroum.kazuar.inputmethod.latin.settings.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

@RunWith(AndroidJUnit4::class)
class TouchCalibrationFlowTest {
    @Test
    fun adaptedBoundaryAndCorrectionCoordinatesUseTheSameOffset() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        Settings.init(context)
        RichInputMethodManager.init(context)
        val locale = Locale.forLanguageTag("ru")
        val editor = EditorInfo().apply {
            packageName = context.packageName
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        }
        Settings.getInstance().loadSettings(context, locale, InputAttributes(editor, false, context.packageName))
        val subtype = RichInputMethodSubtype(InputMethodSubtype.InputMethodSubtypeBuilder()
            .setSubtypeLocale("ru").setSubtypeMode("keyboard")
            .setSubtypeExtraValue("KeyboardLayoutSet=east_slavic").build())
        val themed = ContextThemeWrapper(context, KeyboardTheme.getKeyboardTheme(context).mStyleId)
        val keyboard = KeyboardLayoutSet.Builder(themed, editor).setSubtype(subtype)
            .setKeyboardGeometry(1080, 480).build().getKeyboard(KeyboardId.ELEMENT_ALPHABET)
        val prefs = context.getSharedPreferences("test-touch-calibration-flow", Context.MODE_PRIVATE)
        val calibration = TouchCalibration(prefs)
        prefs.edit().clear().commit()
        try {
            val profile = "ru:portrait"
            keyboard.configureTouchCalibration(calibration, prefs, profile)
            val detector = KeyDetector().apply { setKeyboard(keyboard, 0f, 0f) }
            val key = checkNotNull(keyboard.getKey('п'.code))
            val nextKey = checkNotNull(keyboard.getKey('р'.code))
            val hitBox = Rect(key.hitBox)
            val x = hitBox.right
            val y = hitBox.centerY()
            val offset = key.width / 6
            val pointers = InputPointers(1).apply { addPointerAt(0, x, y, 0, 0) }
            val input = ComposedData(pointers, false, "п")

            assertSame(nextKey, detector.detectHitKey(x, y))
            repeat(12) { calibration.observe(profile, key.code, offset, 0, key.width, key.height) }
            val learnedOffset = calibration.offsetX(profile, key.code, key.width)
            assertTrue(learnedOffset in offset - 1..offset)
            assertSame(key, detector.detectHitKey(x, y))
            assertEquals(x - learnedOffset, keyboard.calibratedTouches(input).mInputPointers.xCoordinates[0])
            assertEquals(x, input.mInputPointers.xCoordinates[0])
            assertEquals(hitBox, key.hitBox)

            keyboard.configureTouchCalibration(calibration, prefs, "ru:landscape")
            assertSame(nextKey, detector.detectHitKey(x, y))
            keyboard.configureTouchCalibration(calibration, prefs, profile)
            prefs.edit().putBoolean(Settings.PREF_ADAPT_TOUCH, false).commit()
            assertSame(nextKey, detector.detectHitKey(x, y))
            assertSame(input, keyboard.calibratedTouches(input))
            repeat(12) { keyboard.observeConfirmedTouches(input) }

            prefs.edit().putBoolean(Settings.PREF_ADAPT_TOUCH, true).commit()
            assertEquals(x - learnedOffset, keyboard.calibratedTouches(input).mInputPointers.xCoordinates[0])
            calibration.reset()
            assertSame(nextKey, detector.detectHitKey(x, y))
            assertEquals(x, keyboard.calibratedTouches(input).mInputPointers.xCoordinates[0])
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
