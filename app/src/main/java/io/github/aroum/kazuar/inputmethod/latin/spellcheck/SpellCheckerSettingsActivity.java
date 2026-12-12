/*
 * Copyright (C) 2011 The Android Open Source Project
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

package io.github.aroum.kazuar.inputmethod.latin.spellcheck;

import android.annotation.TargetApi;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import io.github.aroum.kazuar.inputmethod.latin.settings.PreferenceHostActivity;

import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardTheme;
import io.github.aroum.kazuar.inputmethod.latin.R;
import io.github.aroum.kazuar.inputmethod.latin.permissions.PermissionsManager;
import io.github.aroum.kazuar.inputmethod.latin.utils.FragmentUtils;

import androidx.core.app.ActivityCompat;

/**
 * Spell checker preference screen.
 */
public final class SpellCheckerSettingsActivity extends PreferenceHostActivity
        implements ActivityCompat.OnRequestPermissionsResultCallback {
    private static final String DEFAULT_FRAGMENT = SpellCheckerSettingsFragment.class.getName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        final KeyboardTheme keyboardTheme = KeyboardTheme.getKeyboardTheme(this);
        final String variant = KeyboardTheme.getThemeVariant(keyboardTheme.mThemeId);
        boolean isDark = KeyboardTheme.THEME_VARIANT_DARK.equals(variant);
        if (KeyboardTheme.getIsDayNight(keyboardTheme.mThemeId)) {
            final int currentNightMode = getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
            isDark = (currentNightMode == android.content.res.Configuration.UI_MODE_NIGHT_YES);
        }
        isDark = io.github.aroum.kazuar.inputmethod.keyboard.internal.CustomThemeHelper.getActiveThemeColors(this).isDark;
        if (isDark) {
            setTheme(R.style.platformActivityThemeDark);
        } else {
            setTheme(R.style.platformActivityThemeLight);
        }
        super.onCreate(savedInstanceState);
    }

    @Override
    public Intent getIntent() {
        final Intent modIntent = new Intent(super.getIntent());
        modIntent.putExtra(EXTRA_SHOW_FRAGMENT, DEFAULT_FRAGMENT);
        modIntent.putExtra(EXTRA_NO_HEADERS, true);
        return modIntent;
    }

    @TargetApi(Build.VERSION_CODES.KITKAT)
    @Override
    public boolean isValidFragment(String fragmentName) {
        return FragmentUtils.isValidFragment(fragmentName);
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        PermissionsManager.get(this).onRequestPermissionsResult(
                requestCode, permissions, grantResults);
    }
}
