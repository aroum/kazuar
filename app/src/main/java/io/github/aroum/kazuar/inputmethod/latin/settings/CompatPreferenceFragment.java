// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings;

import android.os.Build;
import android.os.Bundle;
import androidx.fragment.app.DialogFragment;
import androidx.preference.EditTextPreference;
import androidx.preference.EditTextPreferenceDialogFragmentCompat;
import androidx.preference.ListPreference;
import androidx.preference.ListPreferenceDialogFragmentCompat;
import androidx.preference.MultiSelectListPreference;
import androidx.preference.MultiSelectListPreferenceDialogFragmentCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

/** Common AndroidX preference lifecycle and the existing settings storage location. */
public class CompatPreferenceFragment extends PreferenceFragmentCompat {
    private static final String DIALOG_TAG = "kazuar.preference.dialog";

    private Runnable stopFontStyling;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener fontListener =
            (prefs, key) -> {
                if ((CustomFontStore.PREF_FONT.equals(key) || CustomFontStore.PREF_FONTS.equals(key))
                        && isAdded()) {
                    FontViewStyler.apply(requireActivity().getWindow().getDecorView());
                }
            };

    @Override public void onStart() {
        super.onStart();
        getPreferenceManager().getSharedPreferences().registerOnSharedPreferenceChangeListener(fontListener);
        stopFontStyling = FontViewStyler.watch(requireActivity().getWindow().getDecorView());
    }

    @Override public void onStop() {
        if (stopFontStyling != null) stopFontStyling.run();
        stopFontStyling = null;
        getPreferenceManager().getSharedPreferences().unregisterOnSharedPreferenceChangeListener(fontListener);
        super.onStop();
    }

    @Override public void addPreferencesFromResource(int resource) {
        super.addPreferencesFromResource(resource);
        stylePreferences(getPreferenceScreen());
    }

    private static void stylePreferences(androidx.preference.PreferenceGroup group) {
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference preference = group.getPreference(i);
            preference.setIconSpaceReserved(false);
            preference.setSingleLineTitle(false);
            if (preference instanceof androidx.preference.PreferenceGroup)
                stylePreferences((androidx.preference.PreferenceGroup) preference);
        }
    }

    @Override
    public void onCreatePreferences(Bundle state, String rootKey) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            getPreferenceManager().setStorageDeviceProtected();
        }
    }

    @Override
    public void onDisplayPreferenceDialog(Preference preference) {
        // Material activity themes supply the dialog overlay and preserve the current palette.
        DialogFragment dialog;
        if (preference instanceof ListPreference) dialog = new ThemedListDialog();
        else if (preference instanceof MultiSelectListPreference) dialog = new ThemedMultiSelectDialog();
        else if (preference instanceof EditTextPreference) dialog = new ThemedEditTextDialog();
        else { super.onDisplayPreferenceDialog(preference); return; }
        if (getParentFragmentManager().isStateSaved()
                || getParentFragmentManager().findFragmentByTag(DIALOG_TAG) != null) return;
        Bundle arguments = new Bundle();
        arguments.putString("key", preference.getKey());
        dialog.setArguments(arguments);
        dialog.setTargetFragment(this, 0);
        dialog.show(getParentFragmentManager(), DIALOG_TAG);
    }

    // Public no-argument constructors let FragmentManager restore the themed dialogs.
    @androidx.annotation.Keep
    public static class ThemedListDialog extends ListPreferenceDialogFragmentCompat {
        private Runnable stopFontStyling;
        @Override public void onStart() {
            super.onStart();
            stopFontStyling = FontViewStyler.watchDialog(requireDialog().getWindow().getDecorView());
        }
        @Override public void onStop() {
            if (stopFontStyling != null) stopFontStyling.run();
            stopFontStyling = null;
            super.onStop();
        }
    }
    @androidx.annotation.Keep
    public static class ThemedMultiSelectDialog extends MultiSelectListPreferenceDialogFragmentCompat {
        private Runnable stopFontStyling;
        @Override public void onStart() {
            super.onStart();
            stopFontStyling = FontViewStyler.watchDialog(requireDialog().getWindow().getDecorView());
        }
        @Override public void onStop() {
            if (stopFontStyling != null) stopFontStyling.run();
            stopFontStyling = null;
            super.onStop();
        }
    }
    @androidx.annotation.Keep
    public static class ThemedEditTextDialog extends EditTextPreferenceDialogFragmentCompat {
        private Runnable stopFontStyling;
        @Override public void onStart() {
            super.onStart();
            stopFontStyling = FontViewStyler.watchDialog(requireDialog().getWindow().getDecorView());
        }
        @Override public void onStop() {
            if (stopFontStyling != null) stopFontStyling.run();
            stopFontStyling = null;
            super.onStop();
        }
    }
}
