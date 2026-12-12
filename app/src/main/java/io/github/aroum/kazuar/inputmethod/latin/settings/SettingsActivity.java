/*
 * Copyright (C) 2012 The Android Open Source Project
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

import androidx.appcompat.app.ActionBar;
import android.content.Intent;
import android.os.Bundle;
import io.github.aroum.kazuar.inputmethod.latin.settings.PreferenceHostActivity;

import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardTheme;
import io.github.aroum.kazuar.inputmethod.latin.R;
import io.github.aroum.kazuar.inputmethod.latin.permissions.PermissionsManager;
import io.github.aroum.kazuar.inputmethod.latin.utils.FragmentUtils;

import androidx.core.app.ActivityCompat;

public final class SettingsActivity extends PreferenceHostActivity
        implements ActivityCompat.OnRequestPermissionsResultCallback {
    private static final String DEFAULT_FRAGMENT = SettingsFragment.class.getName();

    public static final String EXTRA_ENTRY_KEY = "entry";
    public static final String EXTRA_ENTRY_VALUE_LONG_PRESS_COMMA = "long_press_comma";
    public static final String EXTRA_ENTRY_VALUE_APP_ICON = "app_icon";
    public static final String EXTRA_ENTRY_VALUE_NOTICE_DIALOG = "important_notice";
    public static final String EXTRA_ENTRY_VALUE_SYSTEM_SETTINGS = "system_settings";

    private boolean mShowHomeAsUp;

    @Override
    protected void onCreate(final Bundle savedState) {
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
        super.onCreate(savedState);
        final ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
            actionBar.setHomeButtonEnabled(true);
        }
    }

    @Override
    protected void onPostResume() {
        super.onPostResume();
        io.github.aroum.kazuar.inputmethod.latin.diagnostics.CrashReportDialog.notifyIfNew(this);
    }

    @Override
    public Intent getIntent() {
        final Intent intent = super.getIntent();
        final String fragment = intent.getStringExtra(EXTRA_SHOW_FRAGMENT);
        if (fragment == null) {
            intent.putExtra(EXTRA_SHOW_FRAGMENT, DEFAULT_FRAGMENT);
        }
        intent.putExtra(EXTRA_NO_HEADERS, true);
        return intent;
    }

    @Override
    public boolean isValidFragment(final String fragmentName) {
        return FragmentUtils.isValidFragment(fragmentName);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        PermissionsManager.get(this).onRequestPermissionsResult(requestCode, permissions, grantResults);
    }
}
