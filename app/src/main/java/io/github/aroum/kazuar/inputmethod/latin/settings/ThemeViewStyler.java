// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.core.graphics.ColorUtils;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import io.github.aroum.kazuar.inputmethod.keyboard.internal.CustomThemeHelper;
import io.github.aroum.kazuar.inputmethod.keyboard.internal.CustomThemeHelper.ThemeColors;
import io.github.aroum.kazuar.inputmethod.latin.R;
import io.github.aroum.kazuar.inputmethod.latin.utils.DeviceProtectedUtils;

/** Runtime palette application, including views created or recycled after a screen is opened. */
public final class ThemeViewStyler {
    private ThemeViewStyler() {}

    public static Runnable watch(View root) {
        android.view.ViewTreeObserver.OnGlobalLayoutListener layout = () -> apply(root);
        android.content.SharedPreferences prefs = DeviceProtectedUtils.getSharedPreferences(root.getContext());
        android.content.SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> {
            if (key == null || key.equals("pref_custom_theme_json") || key.equals("pref_keyboard_theme_20140509"))
                root.post(() -> apply(root));
        };
        root.getViewTreeObserver().addOnGlobalLayoutListener(layout);
        prefs.registerOnSharedPreferenceChangeListener(listener);
        apply(root);
        return () -> {
            if (root.getViewTreeObserver().isAlive()) root.getViewTreeObserver().removeOnGlobalLayoutListener(layout);
            prefs.unregisterOnSharedPreferenceChangeListener(listener);
        };
    }

    /** Public window inspection catches menu/spinner popups owned by this activity, never IME windows. */
    public static void attachPopupPalettes(View owner) {
        if (owner.getApplicationWindowToken() == null) return;
        for (View popup : android.view.inspector.WindowInspector.getGlobalWindowViews()) {
            if (popup == owner) continue;
            if (!(popup.getLayoutParams() instanceof android.view.WindowManager.LayoutParams)) continue;
            android.view.WindowManager.LayoutParams params =
                    (android.view.WindowManager.LayoutParams) popup.getLayoutParams();
            // WindowInspector includes roots before their first traversal attaches the view.
            // At that point only LayoutParams.token identifies the containing window.
            boolean owned = owner.getApplicationWindowToken().equals(popup.getApplicationWindowToken())
                    || owner.getWindowToken() != null && owner.getWindowToken().equals(params.token);
            if (!owned) continue;
            int type = params.type;
            if (type != android.view.WindowManager.LayoutParams.TYPE_APPLICATION_PANEL
                    && type != android.view.WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL
                    && type != android.view.WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG) continue;
            if (Boolean.TRUE.equals(popup.getTag(R.id.theme_popup_attached))) continue;
            popup.setTag(R.id.theme_popup_attached, true);
            Runnable stop = FontViewStyler.watchDialog(popup);
            popup.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) {}
                @Override public void onViewDetachedFromWindow(View view) {
                    stop.run();
                    view.setTag(R.id.theme_popup_attached, null);
                    view.removeOnAttachStateChangeListener(this);
                }
            });
        }
    }

    public static void apply(View root) {
        ThemeColors palette = CustomThemeHelper.getActiveThemeColors(root.getContext());
        Drawable background = root.getBackground();
        int surface = Boolean.TRUE.equals(root.getTag(R.id.theme_dialog_root))
                ? palette.menuSurface : palette.menuBackground;
        if (background != null) background.mutate().setTint(surface);
        java.util.List<Integer> key = java.util.Arrays.asList(palette.menuBackground, palette.menuSurface,
                palette.menuText, palette.menuSecondaryText, palette.menuAccent, palette.menuSelection,
                palette.menuOutline, palette.menuError, palette.menuOnAccent);
        apply(root, palette, false, key, Boolean.TRUE.equals(root.getTag(R.id.theme_dialog_root)));
    }

    private static ColorStateList text(int color) {
        return new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                new int[]{ColorUtils.setAlphaComponent(color, 97), color});
    }

    public static void applyMenu(Menu menu, ThemeColors c) {
        if (menu == null) return;
        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            ColorStateList iconTint = item.getIconTintList();
            if (iconTint == null || iconTint.getDefaultColor() != c.menuText)
                item.setIconTintList(text(c.menuText));
            if (item.getTitle() != null) {
                int color = item.isEnabled() ? c.menuText : ColorUtils.setAlphaComponent(c.menuText, 97);
                CharSequence current = item.getTitle();
                ForegroundColorSpan[] spans = current instanceof Spanned
                        ? ((Spanned) current).getSpans(0, current.length(), ForegroundColorSpan.class)
                        : new ForegroundColorSpan[0];
                if (spans.length != 1 || spans[0].getForegroundColor() != color) {
                    SpannableString title = new SpannableString(current.toString());
                    title.setSpan(new ForegroundColorSpan(color), 0, title.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    item.setTitle(title);
                }
            }
            if (item.hasSubMenu()) applyMenu(item.getSubMenu(), c);
        }
    }

    static final class SettingsSegment extends RippleDrawable {
        private final GradientDrawable surface;

        SettingsSegment(float top, float bottom, ThemeColors palette) {
            this(new GradientDrawable(), palette);
            surface.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        }

        private SettingsSegment(GradientDrawable surface, ThemeColors palette) {
            super(ColorStateList.valueOf(ColorUtils.setAlphaComponent(palette.menuAccent, 32)), surface, null);
            this.surface = surface;
            setSurfaceColor(palette.menuSurface);
        }

        void setSurfaceColor(int color) {
            surface.setColor(color);
        }
    }

    private record AppliedPalette(java.util.List<Integer> colors, boolean heading) {}

    private static void apply(View view, ThemeColors c, boolean heading, java.util.List<Integer> key, boolean surfaceWindow) {
        heading |= view.isAccessibilityHeading();
        AppliedPalette previous = (AppliedPalette) view.getTag(R.id.theme_palette_key);
        boolean changed = previous == null || previous.heading() != heading || !previous.colors().equals(key);
        if (changed) view.setTag(R.id.theme_palette_key, new AppliedPalette(key, heading));
        if (view instanceof MaterialToolbar) {
            MaterialToolbar toolbar = (MaterialToolbar) view;
            if (changed) {
                toolbar.setBackgroundColor(c.menuBackground);
                toolbar.setTitleTextColor(c.menuText);
                toolbar.setSubtitleTextColor(c.menuSecondaryText);
                toolbar.setNavigationIconTint(c.menuText);
            }
            // Navigation/overflow drawables can be installed after the toolbar's first layout.
            if (toolbar.getNavigationIcon() != null) toolbar.getNavigationIcon().mutate().setTint(c.menuText);
            if (toolbar.getOverflowIcon() != null) toolbar.getOverflowIcon().mutate().setTint(c.menuText);
            applyMenu(toolbar.getMenu(), c);
            return;
        }
        if (changed) {
            if (surfaceWindow && view instanceof ViewGroup && view.getBackground() != null)
                view.getBackground().mutate().setTint(c.menuSurface);
            if (view.getBackground() instanceof SettingsSegment segment) segment.setSurfaceColor(c.menuSurface);
            if (view.getBackground() instanceof RippleDrawable ripple)
                ripple.setColor(
                        ColorStateList.valueOf(ColorUtils.setAlphaComponent(c.menuAccent, 32)));
            if (view instanceof MaterialSwitch) {
                MaterialSwitch toggle = (MaterialSwitch) view;
                toggle.setThumbTintList(new ColorStateList(new int[][]{
                        new int[]{android.R.attr.state_checked}, new int[]{}}, new int[]{c.menuOnAccent, c.menuOutline}));
                toggle.setThumbIconTintList(ColorStateList.valueOf(c.menuAccent));
                toggle.setTrackDecorationTintList(ColorStateList.valueOf(c.menuOutline));
                toggle.setTrackTintList(new ColorStateList(new int[][]{
                        new int[]{android.R.attr.state_checked}, new int[]{}}, new int[]{c.menuAccent, c.menuSelection}));
            } else if (view instanceof CompoundButton) {
                ((CompoundButton) view).setButtonTintList(ColorStateList.valueOf(c.menuAccent));
            }
            if (view instanceof TextView) {
                TextView text = (TextView) view;
                int color = view.getId() == android.R.id.summary || view.getId() == android.R.id.text2
                        ? c.menuSecondaryText : heading ? c.menuAccent : c.menuText;
                if (view instanceof Button && !(view instanceof CompoundButton)) color = c.menuAccent;
                if (view.getId() == com.google.android.material.R.id.textinput_error) color = c.menuError;
                if (view instanceof MaterialButton) {
                    MaterialButton button = (MaterialButton) view;
                    ColorStateList fill = button.getBackgroundTintList();
                    if (fill != null && android.graphics.Color.alpha(fill.getDefaultColor()) != 0) {
                        button.setBackgroundTintList(text(c.menuAccent));
                        color = c.menuOnAccent;
                    }
                    button.setIconTint(ColorStateList.valueOf(color));
                }
                text.setTextColor(text(color));
                text.setHintTextColor(text(c.menuSecondaryText));
                text.setHighlightColor(c.menuSelection);
                for (Drawable icon : text.getCompoundDrawablesRelative()) if (icon != null) icon.mutate().setTint(c.menuAccent);
                if (view instanceof EditText) view.setBackgroundTintList(ColorStateList.valueOf(c.menuAccent));
            }
            if (view instanceof ImageView) ((ImageView) view).setImageTintList(text(c.menuAccent));
            if (view instanceof com.google.android.material.textfield.TextInputLayout) {
                com.google.android.material.textfield.TextInputLayout input =
                        (com.google.android.material.textfield.TextInputLayout) view;
                input.setBoxStrokeColor(c.menuAccent);
                input.setErrorTextColor(text(c.menuError));
                input.setDefaultHintTextColor(text(c.menuSecondaryText));
            }
            if (view instanceof ProgressBar) {
                ((ProgressBar) view).setProgressTintList(ColorStateList.valueOf(c.menuAccent));
                ((ProgressBar) view).setIndeterminateTintList(ColorStateList.valueOf(c.menuAccent));
                ((ProgressBar) view).setProgressBackgroundTintList(ColorStateList.valueOf(c.menuSelection));
                ((ProgressBar) view).setSecondaryProgressTintList(ColorStateList.valueOf(c.menuOutline));
                if (view instanceof android.widget.SeekBar)
                    ((android.widget.SeekBar) view).setThumbTintList(ColorStateList.valueOf(c.menuAccent));
            }
            if (view.getId() == R.id.settings_content) view.setBackgroundColor(c.menuBackground);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) apply(group.getChildAt(i), c, heading, key, surfaceWindow);
        }
    }
}
