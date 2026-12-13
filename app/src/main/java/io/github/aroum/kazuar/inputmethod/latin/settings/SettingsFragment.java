/*
 * Copyright (C) 2008 The Android Open Source Project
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

import static io.github.aroum.kazuar.inputmethod.latin.settings.PreferenceHostActivity.getSettingsActionBar;

import androidx.appcompat.app.ActionBar;
import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import android.provider.Settings.Secure;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;

import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;

import io.github.aroum.kazuar.inputmethod.keyboard.internal.CustomThemeHelper;

import io.github.aroum.kazuar.inputmethod.latin.R;
import io.github.aroum.kazuar.inputmethod.latin.utils.ApplicationUtils;
import io.github.aroum.kazuar.inputmethod.latin.utils.FeedbackUtils;
import io.github.aroum.kazuar.inputmethod.latin.utils.JniUtils;
import io.github.aroum.kazuar.inputmethodcommon.InputMethodSettingsFragment;

public final class SettingsFragment extends InputMethodSettingsFragment {
    private static final String BACKUP_SCREEN = "screen_backup";
    private static final int NO_MENU_GROUP = Menu.NONE;
    // The first menu item id and order.
    private static final int MENU_ABOUT = Menu.FIRST;
    // The second menu item id and order.
    private static final int MENU_HELP_AND_FEEDBACK = Menu.FIRST + 1;

    @Override
    public void onCreate(final Bundle icicle) {
        super.onCreate(icicle);
        setHasOptionsMenu(true);
        setInputMethodSettingsCategoryTitle(R.string.language_selection_title);
        setSubtypeEnablerTitle(R.string.select_language);
        setSubtypeEnablerIcon(R.drawable.ic_settings_languages);
        addPreferencesFromResource(R.xml.prefs);
        final PreferenceScreen preferenceScreen = getPreferenceScreen();
        preferenceScreen.setTitle(
                ApplicationUtils.getActivityTitleResId(getActivity(), SettingsActivity.class));
        if (!JniUtils.sHaveGestureLib) {
            // Screen gesture has been removed from prefs.xml
        }
    }

    @Override
    public void onViewCreated(View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setDivider(null);
    }

    @Override
    protected RecyclerView.Adapter<PreferenceViewHolder> onCreateAdapter(PreferenceScreen screen) {
        return new PreferenceGroupAdapter(screen) {
            @Override
            public void onBindViewHolder(PreferenceViewHolder holder, int position) {
                super.onBindViewHolder(holder, position);
                boolean backup = BACKUP_SCREEN.equals(getItem(position).getKey());
                boolean first = position == 0 || backup;
                boolean last = position == getItemCount() - 1
                        || BACKUP_SCREEN.equals(getItem(position + 1).getKey());
                View row = holder.itemView;
                var resources = row.getResources();
                float outer = resources.getDimension(R.dimen.settings_menu_group_radius);
                float inner = resources.getDimension(R.dimen.settings_menu_segment_radius);
                row.setBackground(new ThemeViewStyler.SettingsSegment(
                        first ? outer : inner, last ? outer : inner,
                        CustomThemeHelper.getActiveThemeColors(row.getContext())));
                row.setMinimumHeight(resources.getDimensionPixelSize(R.dimen.settings_menu_row_height));

                int gutter = resources.getDimensionPixelSize(R.dimen.settings_menu_gutter);
                int groupGap = resources.getDimensionPixelSize(R.dimen.settings_menu_group_gap);
                int rowGap = resources.getDimensionPixelSize(R.dimen.settings_menu_row_gap);
                RecyclerView.LayoutParams params = (RecyclerView.LayoutParams) row.getLayoutParams();
                params.setMargins(gutter, position == 0 ? gutter : backup ? groupGap : rowGap,
                        gutter, position == getItemCount() - 1 ? gutter : 0);
                row.setLayoutParams(params);
            }
        };
    }

    @Override
    public void onResume() {
        super.onResume();
        final ActionBar actionBar = getSettingsActionBar(getActivity());
        final CharSequence screenTitle = getPreferenceScreen().getTitle();
        if (actionBar != null && screenTitle != null) {
            actionBar.setTitle(screenTitle);
        }
    }

    @Override
    public void onCreateOptionsMenu(final Menu menu, final MenuInflater inflater) {
        if (FeedbackUtils.isHelpAndFeedbackFormSupported()) {
            menu.add(NO_MENU_GROUP, MENU_HELP_AND_FEEDBACK /* itemId */,
                    MENU_HELP_AND_FEEDBACK /* order */, R.string.help_and_feedback);
        }
        final int aboutResId = FeedbackUtils.getAboutKeyboardTitleResId();
        if (aboutResId != 0) {
            menu.add(NO_MENU_GROUP, MENU_ABOUT /* itemId */, MENU_ABOUT /* order */, aboutResId);
        }
    }

    @Override
    public boolean onOptionsItemSelected(final MenuItem item) {
        final Activity activity = getActivity();
        if (!isUserSetupComplete(activity)) {
            // If setup is not complete, it's not safe to launch Help or other activities
            // because they might go to the Play Store.  See b/19866981.
            return true;
        }
        final int itemId = item.getItemId();
        if (itemId == MENU_HELP_AND_FEEDBACK) {
            FeedbackUtils.showHelpAndFeedbackForm(activity);
            return true;
        }
        if (itemId == MENU_ABOUT) {
            final Intent aboutIntent = FeedbackUtils.getAboutKeyboardIntent(activity);
            if (aboutIntent != null) {
                startActivity(aboutIntent);
                return true;
            }
        }
        return super.onOptionsItemSelected(item);
    }

    private static boolean isUserSetupComplete(final Activity activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return true;
        }
        return Secure.getInt(activity.getContentResolver(), "user_setup_complete", 0) != 0;
    }
}
