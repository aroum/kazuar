/*
 * Copyright (C) 2014 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.aroum.kazuar.inputmethod.latin.settings

import android.os.Build
import android.os.Bundle
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.TwoStatePreference
import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardTheme
import io.github.aroum.kazuar.inputmethod.latin.R
import io.github.aroum.kazuar.inputmethod.latin.common.Constants
import io.github.aroum.kazuar.inputmethod.latin.define.ProductionFlags
import java.util.*

/**
 * "Appearance" settings sub screen.
 */
class AppearanceSettingsFragment : SubScreenFragment(), Preference.OnPreferenceChangeListener {

    private var selectedThemeId = 0

    private lateinit var themeFamilyPref: ListPreference
    private lateinit var themeVariantPref: ListPreference
    private lateinit var keyBordersPref: TwoStatePreference
    private var dayNightPref: TwoStatePreference? = null


    private val REQ_LOAD_CUSTOM_FILE = 2001
    private val REQ_IMPORT_FONT = 2002

    override fun onCreate(icicle: Bundle?) {
        super.onCreate(icicle)
        addPreferencesFromResource(R.xml.prefs_screen_appearance)
        val keyboardTheme = KeyboardTheme.getKeyboardTheme(activity)
        selectedThemeId = keyboardTheme.mThemeId

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            removePreference(Settings.PREF_THEME_DAY_NIGHT)
        }
        setupTheme()
        setupFonts()
        setupLayoutsAndIcon()
        KeyPreviewSettings.setup(this)

        if (!ProductionFlags.IS_SPLIT_KEYBOARD_SUPPORTED) {
            removePreference(Settings.PREF_ENABLE_SPLIT_KEYBOARD_PORTRAIT)
            removePreference(Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE)
        }
        setupKeyboardHeight(
                Settings.PREF_KEYBOARD_HEIGHT_SCALE, SettingsValues.DEFAULT_SIZE_SCALE)
        setupKeyboardRowGap(
                Settings.PREF_KEYBOARD_ROW_GAP_SCALE, SettingsValues.DEFAULT_SIZE_SCALE)
    }

    override fun onResume() {
        super.onResume()
        updateThemePreferencesState()
        refreshFonts()
    }

    override fun onPreferenceChange(preference: Preference, value: Any?): Boolean {
        (preference as? ListPreference)?.apply {
            summary = entries[entryValues.indexOfFirst { it == value }]
        }
        saveSelectedThemeId()
        return true
    }

    private fun saveSelectedThemeId(
            family: String = themeFamilyPref.value,
            variant: String = themeVariantPref.value,
            keyBorders: Boolean = keyBordersPref.isChecked,
            dayNight: Boolean = dayNightPref?.isChecked ?: false,
            amoledMode: Boolean = false
    ) {
        selectedThemeId = KeyboardTheme.getThemeForParameters(family, variant, keyBorders, dayNight, amoledMode)
        KeyboardTheme.saveKeyboardThemeId(selectedThemeId, sharedPreferences)
    }

    private fun updateThemePreferencesState(skipThemeFamily: Boolean = false, skipThemeVariant: Boolean = false) {
        val themeFamily = KeyboardTheme.getThemeFamily(selectedThemeId)
        val isLegacyFamily = KeyboardTheme.THEME_FAMILY_HOLO == themeFamily
        if (!skipThemeFamily) {
            themeFamilyPref.apply {
                value = themeFamily
                summary = themeFamily
            }
        }
        val variants = KeyboardTheme.THEME_VARIANTS[themeFamily]!!
        val variant = KeyboardTheme.getThemeVariant(selectedThemeId)
        if (!skipThemeVariant) {
            themeVariantPref.apply {
                entries = variants
                entryValues = variants
                value = variant ?: variants[0]
                summary = variant ?: "Auto"
                isEnabled = isLegacyFamily || !KeyboardTheme.getIsDayNight(selectedThemeId)
            }
        }
        keyBordersPref.apply {
            isEnabled = !isLegacyFamily
            isChecked = isLegacyFamily || KeyboardTheme.getHasKeyBorders(selectedThemeId)
        }
        dayNightPref?.apply {
            isEnabled = !isLegacyFamily
            isChecked = !isLegacyFamily && KeyboardTheme.getIsDayNight(selectedThemeId)
        }
    }

    private fun setupTheme() {
        themeFamilyPref = preferenceScreen.findPreference<Preference>(Settings.PREF_THEME_FAMILY) as ListPreference
        themeFamilyPref.apply {
            entries = KeyboardTheme.THEME_FAMILIES
            entryValues = KeyboardTheme.THEME_FAMILIES
            onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, value ->
                summary = entries[entryValues.indexOfFirst { it == value }]
                saveSelectedThemeId(family = value as String)
                updateThemePreferencesState(skipThemeFamily = true)
                true
            }
        }
        themeVariantPref = preferenceScreen.findPreference<Preference>(Settings.PREF_THEME_VARIANT) as ListPreference
        themeVariantPref.apply {
            onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, value ->
                summary = entries[entryValues.indexOfFirst { it == value }]
                saveSelectedThemeId(variant = value as String)
                updateThemePreferencesState(skipThemeFamily = true, skipThemeVariant = true)
                true
            }
        }
        keyBordersPref = preferenceScreen.findPreference<Preference>(Settings.PREF_THEME_KEY_BORDERS) as TwoStatePreference
        keyBordersPref.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, value ->
            saveSelectedThemeId(keyBorders = value as Boolean)
            updateThemePreferencesState(skipThemeFamily = true)
            true
        }
        dayNightPref = preferenceScreen.findPreference<Preference>(Settings.PREF_THEME_DAY_NIGHT) as? TwoStatePreference
        dayNightPref?.onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, value ->
            saveSelectedThemeId(dayNight = value as Boolean)
            updateThemePreferencesState(skipThemeFamily = true)
            true
        }
    }

    private fun setupKeyboardHeight(prefKey: String, defaultValue: Float) {
        val prefs = sharedPreferences
        val pref = findPreference<Preference>(prefKey) as? SeekBarDialogPreference
        pref?.setInterface(object : SeekBarDialogPreference.ValueProxy {

            private fun getValueFromPercentage(percentage: Int) =  percentage / PERCENTAGE_FLOAT

            private fun getPercentageFromValue(floatValue: Float) = (floatValue * PERCENTAGE_FLOAT).toInt()

            override fun writeValue(value: Int, key: String) = prefs.edit()
                    .putFloat(key, getValueFromPercentage(value)).apply()

            override fun writeDefaultValue(key: String) = prefs.edit().remove(key).apply()

            override fun readValue(key: String) = getPercentageFromValue(
                    Settings.readKeyboardHeight(prefs, defaultValue))

            override fun readDefaultValue(key: String) = getPercentageFromValue(defaultValue)

            override fun getValueText(value: Int) = String.format(Locale.ROOT, "%d%%", value)

            override fun feedbackValue(value: Int) = Unit
        })
    }

    private fun setupKeyboardRowGap(prefKey: String, defaultValue: Float) {
        val prefs = sharedPreferences
        val pref = findPreference<Preference>(prefKey) as? SeekBarDialogPreference
        pref?.setInterface(object : SeekBarDialogPreference.ValueProxy {

            private fun getValueFromPercentage(percentage: Int) = percentage / PERCENTAGE_FLOAT

            private fun getPercentageFromValue(floatValue: Float) = (floatValue * PERCENTAGE_FLOAT).toInt()

            override fun writeValue(value: Int, key: String) = prefs.edit()
                    .putFloat(key, getValueFromPercentage(value)).apply()

            override fun writeDefaultValue(key: String) = prefs.edit().remove(key).apply()

            override fun readValue(key: String) = getPercentageFromValue(
                    Settings.readKeyboardRowGap(prefs, defaultValue))

            override fun readDefaultValue(key: String) = getPercentageFromValue(defaultValue)

            override fun getValueText(value: Int) = String.format(Locale.ROOT, "%d%%", value)

            override fun feedbackValue(value: Int) = Unit
        })
    }

    private fun setupFonts() {
        findPreference<ListPreference>(CustomFontStore.PREF_FONT)?.onPreferenceChangeListener =
            Preference.OnPreferenceChangeListener { _, value ->
                sharedPreferences.edit().putString(CustomFontStore.PREF_FONT, value as String).apply()
                refreshFonts()
                true
            }
        findPreference<Preference>("pref_import_font")?.setOnPreferenceClickListener {
            startActivityForResult(android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }, REQ_IMPORT_FONT)
            true
        }
        findPreference<Preference>("pref_remove_font")?.setOnPreferenceClickListener {
            val fonts = CustomFontStore.displayEntries(requireContext(), sharedPreferences)
            io.github.aroum.kazuar.inputmethod.latin.settings.ThemeDialogBuilder(requireContext()).setTitle(R.string.font_remove)
                .setItems(fonts.map { it.name }.toTypedArray()) { _, index ->
                    CustomFontStore.remove(sharedPreferences, fonts[index].id)
                    refreshFonts()
                }.setNegativeButton(android.R.string.cancel, null).show()
            true
        }
        refreshFonts()
    }

    private fun refreshFonts() {
        val prefs = sharedPreferences
        val fonts = CustomFontStore.displayEntries(requireContext(), prefs)
        findPreference<ListPreference>(CustomFontStore.PREF_FONT)?.apply {
            entries = (listOf(getString(R.string.font_system), getString(R.string.font_monospace)) + fonts.map { it.name }).toTypedArray()
            entryValues = (listOf(CustomFontStore.SYSTEM, CustomFontStore.MONOSPACE) + fonts.map { it.id }).toTypedArray()
            value = prefs.getString(CustomFontStore.PREF_FONT, CustomFontStore.SYSTEM)
            summary = entry
        }
        findPreference<Preference>("pref_remove_font")?.isEnabled = fonts.isNotEmpty()
    }

    private fun setupLayoutsAndIcon() {
        val iconStylePref = findPreference<Preference>("pref_icon_style") as? ListPreference
        iconStylePref?.apply {
            value = sharedPreferences?.getString("pref_icon_style", "aroum")
            summary = entry
            onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _, value ->
                val strVal = value as String
                iconStylePref.value = strVal
                iconStylePref.summary = iconStylePref.entries[iconStylePref.entryValues.indexOfFirst { it == strVal }]
                io.github.aroum.kazuar.inputmethod.latin.SystemBroadcastReceiver.toggleAppIcon(activity)
                true
            }
        }

        findPreference<Preference>("pref_load_custom_file")?.onPreferenceClickListener = Preference.OnPreferenceClickListener {
            val intent = android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            startActivityForResult(intent, REQ_LOAD_CUSTOM_FILE)
            true
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != android.app.Activity.RESULT_OK || data == null || data.data == null) {
            return
        }

        val uri = data.data ?: return
        val context = activity ?: return

        if (requestCode == REQ_IMPORT_FONT) {
            val app = context.applicationContext
            val prefs = sharedPreferences
            CustomLayoutStore.execute {
                val failure = runCatching {
                    val name = app.contentResolver.query(uri,
                        arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                        if (it.moveToFirst()) it.getString(0) else null
                    } ?: "Imported font"
                    app.contentResolver.openInputStream(uri)?.use {
                        CustomFontStore.importFont(app, prefs, it, name)
                    } ?: error("Cannot open font")
                }.exceptionOrNull()
                CustomLayoutStore.post {
                    android.widget.Toast.makeText(app, if (failure == null) app.getString(R.string.font_imported)
                        else app.getString(R.string.font_import_failed, failure.message), android.widget.Toast.LENGTH_LONG).show()
                    if (isAdded) refreshFonts()
                }
            }
        } else if (requestCode == REQ_LOAD_CUSTOM_FILE) {
            try {
                handleLoadedFile(context, uri)
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, getString(R.string.toast_file_load_failed, e.message), android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun handleLoadedFile(context: android.content.Context, uri: android.net.Uri) {
        val content = context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BackupArchive.readBounded(inputStream, CustomLayoutStore.MAX_BYTES).toString(Charsets.UTF_8)
        } ?: throw Exception("Cannot open file stream")

        val trimmed = content.trim().removePrefix("\uFEFF").trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            try {
                val theme = io.github.aroum.kazuar.inputmethod.keyboard.internal.AnsiThemePalette.validate(trimmed)
                sharedPreferences.edit()
                    .putString("pref_custom_theme_json", theme.toString())
                    .putString(Settings.PREF_THEME_FAMILY, KeyboardTheme.THEME_FAMILY_CUSTOM)
                    .apply()

                selectedThemeId = KeyboardTheme.THEME_ID_CUSTOM
                KeyboardTheme.saveKeyboardThemeId(selectedThemeId, sharedPreferences)

                android.widget.Toast.makeText(context, R.string.toast_custom_theme_loaded, android.widget.Toast.LENGTH_SHORT).show()
                updateThemePreferencesState()
            } catch (e: Exception) {
                throw Exception("Invalid theme JSON format: ${e.message}")
            }
        } else if (trimmed.startsWith("<")) {
            CustomLayoutHelper.handleLoadedLayout(context, uri)
        } else {
            throw Exception(getString(R.string.error_theme_must_start_with_json))
        }
    }

    companion object {
        private const val PERCENTAGE_FLOAT = 100.0f
    }
}