// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings;

import android.content.Context;
import com.google.android.material.materialswitch.MaterialSwitch;
import io.github.aroum.kazuar.inputmethod.latin.R;
import androidx.preference.PreferenceViewHolder;

/** The row opens settings; only its switch changes the override switch. */
public final class AppOverridePreference extends MaterialSwitchPreference {
    private final Runnable open;
    public AppOverridePreference(Context context, Runnable open) {
        super(context);
        this.open = open;
        setSwitchTextOn("");
        setSwitchTextOff("");
    }
    @Override protected void onClick() { open.run(); }
    @Override public void onBindViewHolder(PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        // SwitchPreferenceCompat binds the MaterialSwitch through its stable widget ID.
        MaterialSwitch toggle = (MaterialSwitch) holder.findViewById(R.id.switchWidget);
        if (toggle == null) return;
        toggle.setClickable(true);
        toggle.setFocusable(true);
        toggle.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        toggle.setContentDescription(getTitle() + ": " + getContext().getString(
                io.github.aroum.kazuar.inputmethod.latin.R.string.app_override_enabled));
        // AndroidX binds checked state, persistence and change validation.
    }
}
