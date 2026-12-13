// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.keyboard.internal;

import io.github.aroum.android.common.ThemeColors;
import io.github.aroum.android.common.ThemeJson;
import org.json.JSONObject;

/** The same named sixteen-color JSON palettes accepted by Droidulator. */
public final class AnsiThemePalette {
    public static final int MAX_BYTES = 32 * 1024;
    public static final String[] SLOTS = ThemeJson.ANSI_SLOTS.toArray(new String[0]);
    private final int[] colors;
    public final boolean dark;

    private AnsiThemePalette(int[] colors, boolean dark) { this.colors = colors; this.dark = dark; }

    public static JSONObject validate(String text) throws org.json.JSONException {
        if (text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new IllegalArgumentException("Theme exceeds 32 KiB");
        return ThemeJson.validateAnsi(new JSONObject(text.trim().replaceFirst("^\\uFEFF", "")));
    }

    public static AnsiThemePalette select(JSONObject root, boolean preferDark) throws org.json.JSONException {
        ThemeJson.Variant requested = preferDark ? ThemeJson.Variant.DARK : ThemeJson.Variant.LIGHT;
        ThemeJson.Variant variant = ThemeJson.selectAnsiVariant(root, requested);
        int[] colors = ThemeJson.readAnsi(root, variant);
        for (int i = 0; i < colors.length; i++) colors[i] |= 0xff000000;
        return new AnsiThemePalette(colors, variant == ThemeJson.Variant.DARK);
    }

    public int color(int slot) { return colors[slot]; }

    /** Contrast-relative tone recipes are shared with generated Android resource colors. */
    public int role(String name) {
        try {
            org.json.JSONArray recipe = GeneratedThemeRoles.DATA.getJSONObject(dark ? "dark" : "light").getJSONArray(name);
            String slot = recipe.getString(0);
            int index = ThemeJson.ANSI_SLOTS.indexOf(slot);
            if (index < 0) throw new IllegalArgumentException("Unknown ANSI slot: " + slot);
            int base = color(index);
            if (recipe.length() != 4) return base;
            int[] offsets = {recipe.getInt(1), recipe.getInt(2), recipe.getInt(3)};
            int[] span = dark ? GeneratedThemeRoles.DARK_SPAN : GeneratedThemeRoles.LIGHT_SPAN;
            return ThemeColors.shiftByContrast(base, color(0), color(15), offsets, span);
        } catch (org.json.JSONException error) {
            throw new IllegalStateException("Invalid theme role: " + name, error);
        }
    }

    public CustomThemeHelper.ThemeColors resolve() {
        CustomThemeHelper.ThemeColors c = new CustomThemeHelper.ThemeColors();
        c.isDark = dark;
        c.keyboardBackground = role("keyboardBackground");
        c.keyBackground = role("keyBackground");
        c.keyBackgroundPressed = role("keyBackgroundPressed");
        c.functionalKeyBackground = role("functionalKeyBackground");
        c.functionalKeyBackgroundPressed = role("functionalKeyBackgroundPressed");
        c.keyTextColor = role("keyTextColor");
        c.functionalKeyTextColor = role("functionalKeyTextColor");
        c.keyHintColor = role("keyHintColor");
        c.keyDoubleTapHintColor = role("keyDoubleTapHintColor");
        c.keyBorderColor = role("keyBorderColor");
        c.actionKeyBackground = role("actionKeyBackground");
        c.actionKeyBackgroundPressed = role("actionKeyBackgroundPressed");
        c.menuBackground = role("menuBackground");
        c.menuSurface = role("menuSurface");
        c.menuSelection = role("menuSelection");
        c.menuText = role("menuText");
        c.menuOnAccent = role("menuOnAccent");
        c.menuAccent = role("menuAccent");
        c.menuOutline = role("menuOutline");
        c.menuError = role("menuError");
        c.menuPositive = role("menuPositive");
        c.menuSecondaryText = role("menuSecondaryText");
        c.overlayColor = role("overlayColor");
        return c;
    }
}
