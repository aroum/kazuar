// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings;

import android.content.Context;
import android.view.View;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import io.github.aroum.kazuar.inputmethod.keyboard.internal.CustomThemeHelper;

/** All menu dialogs use the active ANSI palette, including list rows and action buttons. */
public final class ThemeDialogBuilder extends MaterialAlertDialogBuilder {
    public ThemeDialogBuilder(Context context) {
        super(context);
        if (getBackground() != null) getBackground().mutate().setTint(
                CustomThemeHelper.getActiveThemeColors(context).menuSurface);
    }
    @Override public AlertDialog create() {
        AlertDialog dialog = super.create();
        dialog.setOnShowListener(d -> {
            View root = dialog.getWindow().getDecorView();
            Runnable stop = FontViewStyler.watchDialog(root);
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {}
                @Override public void onViewDetachedFromWindow(View view) {
                    stop.run();
                    view.removeOnAttachStateChangeListener(this);
                }
            });
        });
        return dialog;
    }
}
