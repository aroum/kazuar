// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceGroupAdapter
import androidx.recyclerview.widget.RecyclerView
import io.github.aroum.kazuar.inputmethod.latin.R
import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardTheme
import io.github.aroum.kazuar.inputmethod.latin.utils.DeviceProtectedUtils
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import android.os.Looper
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 36])
class SettingsAndroid13Test {
    @Test fun legacyHoloSelectionMigratesAndIsNotOfferedAgain() {
        val context: android.content.Context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = DeviceProtectedUtils.getSharedPreferences(context)
        assertFalse(KeyboardTheme.THEME_FAMILIES.contains(KeyboardTheme.THEME_FAMILY_HOLO))
        for (legacy in listOf(KeyboardTheme.THEME_ID_ICS, KeyboardTheme.THEME_ID_KLP)) {
            KeyboardTheme.saveKeyboardThemeId(legacy, prefs)
            assertEquals(KeyboardTheme.DEFAULT_THEME_ID, KeyboardTheme.getKeyboardTheme(context).mThemeId)
            assertEquals(KeyboardTheme.DEFAULT_THEME_ID.toString(), prefs.getString("pref_keyboard_theme_20140509", null))
        }
    }

    @Test fun settingsGroupRowsAndNavigateToBackup() {
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.supportFragmentManager.executePendingTransactions()
            val fragment = activity.supportFragmentManager.fragments.single() as SettingsFragment
            val list = fragment.listView
            val adapter = list.adapter as PreferenceGroupAdapter
            val resources = activity.resources
            val outer = resources.getDimension(R.dimen.settings_menu_group_radius)
            val inner = resources.getDimension(R.dimen.settings_menu_segment_radius)

            fun row(position: Int): android.view.View {
                val holder = adapter.createViewHolder(list, adapter.getItemViewType(position))
                adapter.bindViewHolder(holder, position)
                return holder.itemView
            }

            fun assertCorners(row: android.view.View, top: Float, bottom: Float) {
                val surface = (row.background as RippleDrawable).getDrawable(0) as GradientDrawable
                assertArrayEquals(floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom),
                    surface.cornerRadii, 0f)
            }

            val advancedPosition = adapter.getPreferenceAdapterPosition("screen_advanced")
            val backupPosition = adapter.getPreferenceAdapterPosition("screen_backup")
            assertEquals(advancedPosition + 1, backupPosition)
            assertCorners(row(0), outer, inner)
            assertCorners(row(advancedPosition), inner, outer)
            val backup = row(backupPosition)
            assertCorners(backup, outer, outer)
            val params = backup.layoutParams as RecyclerView.LayoutParams
            assertEquals(resources.getDimensionPixelSize(R.dimen.settings_menu_group_gap), params.topMargin)
            assertTrue(backup.performClick())
            activity.supportFragmentManager.executePendingTransactions()
            val screen = activity.supportFragmentManager.fragments.single() as BackupSettingsFragment
            assertNotNull(screen.findPreference<Preference>("pref_backup_all_import"))
        }
    }

    @Test fun sensitiveClipboardToggleIsNextToHistoryAndDefaultsOff() {
        val intent = Intent().putExtra(PreferenceHostActivity.EXTRA_SHOW_FRAGMENT, LayoutSettingsFragment::class.java.name)
        Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().use { controller ->
            val activity = controller.get()
            activity.supportFragmentManager.executePendingTransactions()
            val screen = activity.supportFragmentManager.fragments.filterIsInstance<LayoutSettingsFragment>().single()
            val history = screen.findPreference<Preference>(Settings.PREF_ENABLE_CLIPBOARD_HISTORY)!!
            val sensitive = screen.findPreference<Preference>(Settings.PREF_SAVE_SENSITIVE_CLIPS)!!
            assertEquals(history.parent, sensitive.parent)
            assertEquals(Settings.PREF_ENABLE_CLIPBOARD_HISTORY, sensitive.dependency)
            assertFalse(DeviceProtectedUtils.getSharedPreferences(activity)
                    .getBoolean(Settings.PREF_SAVE_SENSITIVE_CLIPS, false))
        }
    }

    @Test fun untrustedFragmentNameIsNotInstantiated() {
        val intent = Intent().putExtra(PreferenceHostActivity.EXTRA_SHOW_FRAGMENT, "org.example.UntrustedFragment")
        Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().use { controller ->
            assertTrue(controller.get().isFinishing)
        }
    }
    @Test fun russianLayoutDialogOpensAndPersistsSelection() {
        chooseLayout("pref_keyboard_layout_ru")
    }

    @Test fun englishLayoutDialogAlsoUpdatesFallbackLayout() {
        chooseLayout("pref_keyboard_layout_en")
    }

    private fun chooseLayout(key: String) {
        val intent = Intent().putExtra(PreferenceHostActivity.EXTRA_SHOW_FRAGMENT,
                LayoutSettingsFragment::class.java.name)
        Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().use { controller ->
            val activity = controller.get()
            activity.supportFragmentManager.executePendingTransactions()
            val screen = activity.supportFragmentManager.fragments.filterIsInstance<LayoutSettingsFragment>().single()
            val preference = screen.findPreference<ListPreference>(key)!!
            preference.performClick()
            activity.supportFragmentManager.executePendingTransactions()
            val dialog = ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
            assertTrue(dialog.isShowing)
            val index = preference.findIndexOfValue("v2")
            assertTrue(index >= 0)
            dialog.listView.performItemClick(null, index, index.toLong())
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("v2", preference.value)
            assertEquals("v2", DeviceProtectedUtils.getSharedPreferences(activity).getString(key, null))
            if (key == "pref_keyboard_layout_en") {
                assertEquals("v2", DeviceProtectedUtils.getSharedPreferences(activity)
                        .getString("pref_keyboard_layout_zz", null))
            }
            assertFalse(dialog.isShowing)
        }
    }

    @Test fun layoutDialogSurvivesActivityRecreation() {
        val intent = Intent().putExtra(PreferenceHostActivity.EXTRA_SHOW_FRAGMENT,
                LayoutSettingsFragment::class.java.name)
        Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().use { controller ->
            controller.get().supportFragmentManager.executePendingTransactions()
            val screen = controller.get().supportFragmentManager.fragments
                    .filterIsInstance<LayoutSettingsFragment>().single()
            screen.findPreference<ListPreference>("pref_keyboard_layout_ru")!!.performClick()
            controller.get().supportFragmentManager.executePendingTransactions()
            controller.recreate()
            controller.get().supportFragmentManager.executePendingTransactions()
            val dialog = ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
            assertTrue(dialog.isShowing)
            val restored = controller.get().supportFragmentManager.fragments
                    .filterIsInstance<LayoutSettingsFragment>().single()
            val preference = restored.findPreference<ListPreference>("pref_keyboard_layout_ru")!!
            val index = preference.findIndexOfValue("v2")
            dialog.listView.performItemClick(null, index, index.toLong())
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals("v2", preference.value)
        }
    }

    @Test fun appearanceOwnsAnimationsAndSizingWhileDebugOwnsCrashReport() {
        val context: android.app.Application = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = DeviceProtectedUtils.getSharedPreferences(context)
        prefs.edit().putFloat(DebugSettings.PREF_KEY_PREVIEW_SHOW_UP_START_X_SCALE, 0.42f)
                .putInt(DebugSettings.PREF_KEY_PREVIEW_SHOW_UP_DURATION, 73).commit()
        val appearanceIntent = Intent().putExtra(PreferenceHostActivity.EXTRA_SHOW_FRAGMENT,
                AppearanceSettingsFragment::class.java.name)
        Robolectric.buildActivity(SettingsActivity::class.java, appearanceIntent).setup().use { controller ->
            val activity = controller.get()
            activity.supportFragmentManager.executePendingTransactions()
            val screen = activity.supportFragmentManager.fragments.single() as AppearanceSettingsFragment
            assertNotNull(screen.findPreference<Preference>(DebugSettings.PREF_RESIZE_KEYBOARD))
            assertNotNull(screen.findPreference<Preference>(DebugSettings.PREF_SLIDING_KEY_INPUT_PREVIEW))
            val scale = screen.findPreference<SeekBarDialogPreference>(DebugSettings.PREF_KEY_PREVIEW_SHOW_UP_START_X_SCALE)!!
            assertEquals("42%", scale.summary.toString())
            assertTrue(screen.findPreference<Preference>(DebugSettings.PREF_KEY_PREVIEW_SHOW_UP_DURATION)!!
                    .summary.toString().contains("73"))
            screen.findPreference<Preference>(DebugSettings.PREF_HAS_CUSTOM_KEY_PREVIEW_ANIMATION_PARAMS)!!.performClick()
            assertTrue(scale.isEnabled)
            scale.performClick()
            activity.supportFragmentManager.executePendingTransactions()
            val dialog = ShadowDialog.getLatestDialog() as androidx.appcompat.app.AlertDialog
            assertTrue(dialog.isShowing)
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).performClick()
            assertEquals(0.42f, prefs.getFloat(DebugSettings.PREF_KEY_PREVIEW_SHOW_UP_START_X_SCALE, 0f), 0.0001f)
        }
        val debugIntent = Intent().putExtra(PreferenceHostActivity.EXTRA_SHOW_FRAGMENT,
                DebugSettingsFragment::class.java.name)
        Robolectric.buildActivity(SettingsActivity::class.java, debugIntent).setup().use { controller ->
            controller.get().supportFragmentManager.executePendingTransactions()
            val screen = controller.get().supportFragmentManager.fragments.single() as DebugSettingsFragment
            assertEquals(screen.getString(R.string.prefs_debug_mode),
                screen.findPreference<Preference>(DebugSettings.PREF_DEBUG_MODE)!!.title)
            assertEquals(io.github.aroum.kazuar.inputmethod.latin.utils.ApplicationUtils
                .getVersionName(controller.get()),
                screen.findPreference<Preference>("pref_build_version")!!.summary)
            assertEquals(screen.getString(R.string.build_revision),
                screen.findPreference<Preference>("pref_build_commit")!!.summary)
            assertNotNull(screen.findPreference<Preference>("pref_crash_report"))
            assertNull(screen.findPreference<Preference>(DebugSettings.PREF_RESIZE_KEYBOARD))
            assertNull(screen.findPreference<Preference>(DebugSettings.PREF_KEY_PREVIEW_SHOW_UP_START_X_SCALE))
            assertNull(screen.findPreference<Preference>(DebugSettings.PREF_SLIDING_KEY_INPUT_PREVIEW))
        }
        Robolectric.buildActivity(SettingsActivity::class.java).setup().use { controller ->
            controller.get().supportFragmentManager.executePendingTransactions()
            val screen = controller.get().supportFragmentManager.fragments.single() as SettingsFragment
            assertNull(screen.findPreference<Preference>("pref_crash_report"))
        }
    }

}
