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

package io.github.aroum.kazuar.inputmethod.latin.settings;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import androidx.preference.Preference;

import io.github.aroum.kazuar.inputmethod.latin.R;
import io.github.aroum.kazuar.inputmethod.latin.userdictionary.UserDictionaryList;
import io.github.aroum.kazuar.inputmethod.latin.userdictionary.UserDictionarySettings;

import java.util.TreeSet;

import io.github.aroum.kazuar.inputmethod.keyboard.TouchCalibration;
import io.github.aroum.kazuar.inputmethod.latin.personalization.BlockedWords;

/**
 * "Text correction" settings sub screen.
 *
 * This settings sub screen handles the following text correction preferences.
 * - Personal dictionary
 * - Add-on dictionaries
 * - Block offensive words
 * - Auto-correction
 * - Auto-correction confidence
 * - Show correction suggestions
 * - Personalized suggestions
 * - Suggest Contact names
 * - Next-word suggestions
 */
public final class CorrectionSettingsFragment extends SubScreenFragment
    implements SharedPreferences.OnSharedPreferenceChangeListener {

    @Override
    public void onCreate(final Bundle icicle) {
        super.onCreate(icicle);
        addPreferencesFromResource(R.xml.prefs_screen_correction);

        final Preference resetTouchCalibration = findPreference("reset_touch_calibration");
        if (resetTouchCalibration != null) {
            resetTouchCalibration.setOnPreferenceClickListener(preference -> {
                final Activity activity = getActivity();
                if (activity == null) return false;
                new TouchCalibration(
                        activity.getSharedPreferences(
                                TouchCalibration.PREFERENCES_NAME,
                                android.content.Context.MODE_PRIVATE)).reset();
                return true;
            });
        }

        final Preference blockedWords = findPreference("blocked_suggestion_words");
        if (blockedWords != null) blockedWords.setOnPreferenceClickListener(preference -> {
            showBlockedWords();
            return true;
        });

        final Preference editPersonalDictionary =
                findPreference(Settings.PREF_EDIT_PERSONAL_DICTIONARY);
        if (editPersonalDictionary != null) {
            overwriteUserDictionaryPreference(editPersonalDictionary);
        }

        refreshEnabledSettings();
    }

    private void showBlockedWords() {
        final Activity activity = getActivity();
        if (activity == null) return;
        final BlockedWords blocked = new BlockedWords(activity.getSharedPreferences(
                BlockedWords.PREFERENCES_NAME, android.content.Context.MODE_PRIVATE));
        final String[] words = blocked.words().stream().sorted().toArray(String[]::new);
        new androidx.appcompat.app.AlertDialog.Builder(activity)
                .setTitle(R.string.blocked_suggestion_words)
                .setItems(words, (dialog, index) -> new androidx.appcompat.app.AlertDialog.Builder(activity)
                        .setTitle(words[index])
                        .setPositiveButton(R.string.unblock_suggestion_word, (confirmation, button) -> {
                            blocked.remove(words[index]);
                            showBlockedWords();
                        })
                        .setNegativeButton(android.R.string.cancel, null).show())
                .setPositiveButton(R.string.block_suggestion_word, (dialog, button) -> {
                    final android.widget.EditText field = new android.widget.EditText(activity);
                    new androidx.appcompat.app.AlertDialog.Builder(activity)
                            .setTitle(R.string.block_suggestion_word)
                            .setView(field)
                            .setPositiveButton(android.R.string.ok, (confirmation, id) -> {
                                if (!blocked.add(field.getText().toString())) {
                                    android.widget.Toast.makeText(activity, R.string.invalid_blocked_word,
                                            android.widget.Toast.LENGTH_SHORT).show();
                                }
                                showBlockedWords();
                            })
                            .setNegativeButton(android.R.string.cancel, null).show();
                })
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    @Override
    public void onSharedPreferenceChanged(final SharedPreferences prefs, final String key) {
        refreshEnabledSettings();
    }

    private void refreshEnabledSettings() {
        setPreferenceEnabled(Settings.PREF_AUTO_CORRECTION_CONFIDENCE,
                Settings.readAutoCorrectEnabled(getSharedPreferences(), getResources()));
    }

    private void overwriteUserDictionaryPreference(final Preference userDictionaryPreference) {
        userDictionaryPreference.setIntent(null);
        final Activity activity = getActivity();
        final TreeSet<String> localeList = UserDictionaryList.getUserDictionaryLocalesSet(activity);
        if (null == localeList) {
            // The locale list is null if and only if the user dictionary service is
            // not present or disabled. In this case we need to remove the preference.
            getPreferenceScreen().removePreference(userDictionaryPreference);
        } else if (localeList.size() <= 1) {
            userDictionaryPreference.setFragment(UserDictionarySettings.class.getName());
            // If the size of localeList is 0, we don't set the locale parameter in the
            // extras. This will be interpreted by the UserDictionarySettings class as
            // meaning "the current locale".
            // Note that with the current code for UserDictionaryList#getUserDictionaryLocalesSet()
            // the locale list always has at least one element, since it always includes the current
            // locale explicitly. @see UserDictionaryList.getUserDictionaryLocalesSet().
            if (localeList.size() == 1) {
                final String locale = (String)localeList.toArray()[0];
                userDictionaryPreference.getExtras().putString("locale", locale);
            }
        } else {
            userDictionaryPreference.setFragment(UserDictionaryList.class.getName());
        }
    }

}
