// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings;

import android.content.Context;
import android.util.AttributeSet;
import androidx.preference.SwitchPreferenceCompat;
import io.github.aroum.kazuar.inputmethod.latin.R;

/** AndroidX persistence and accessibility with the Material 3 switch widget. */
public class MaterialSwitchPreference extends SwitchPreferenceCompat {
    public MaterialSwitchPreference(Context context) { this(context, null); }
    public MaterialSwitchPreference(Context context, AttributeSet attrs) {
        super(context, attrs);
        setWidgetLayoutResource(R.layout.preference_widget_material_switch);
        setIconSpaceReserved(false);
        setSingleLineTitle(false);
        setSwitchTextOn("");
        setSwitchTextOff("");
    }
}
