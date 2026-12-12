// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.keyboard.internal;

import org.json.JSONObject;

/** The same named sixteen-color JSON palettes accepted by Droidulator. */
public final class AnsiThemePalette {
    public static final int MAX_BYTES = 32 * 1024;
    public static final String[] SLOTS = {"black", "red", "green", "yellow", "blue", "magenta", "cyan", "white",
            "bright_black", "bright_red", "bright_green", "bright_yellow", "bright_blue", "bright_magenta", "bright_cyan", "bright_white"};
    private final int[] colors;
    public final boolean dark;

    private AnsiThemePalette(int[] colors, boolean dark) { this.colors = colors; this.dark = dark; }

    public static JSONObject validate(String text) throws org.json.JSONException {
        if (text.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > MAX_BYTES)
            throw new IllegalArgumentException("Theme exceeds 32 KiB");
        JSONObject root = new JSONObject(text.trim().replaceFirst("^\\uFEFF", ""));
        Object name = root.opt("name");
        if (name != null && (!(name instanceof String) || ((String) name).trim().length() > 80))
            throw new IllegalArgumentException("Invalid theme name");
        boolean found = false;
        for (String mode : new String[]{"dark", "light"}) {
            if (!root.has(mode)) continue;
            found = true;
            read(root.getJSONObject(mode));
        }
        if (!found) throw new IllegalArgumentException("Theme needs a dark or light ANSI palette");
        return root;
    }

    private static int[] read(JSONObject palette) throws org.json.JSONException {
        if (palette.length() != SLOTS.length) throw new IllegalArgumentException("Each palette needs exactly 16 ANSI colors");
        int[] result = new int[SLOTS.length];
        for (int i = 0; i < SLOTS.length; i++) {
            Object value = palette.get(SLOTS[i]);
            if (!(value instanceof String) || !((String) value).matches("#[0-9a-fA-F]{6}"))
                throw new IllegalArgumentException("Invalid ANSI color: " + SLOTS[i]);
            result[i] = (int) (0xff000000L | Long.parseLong(((String) value).substring(1), 16));
        }
        return result;
    }

    public static AnsiThemePalette select(JSONObject root, boolean preferDark) throws org.json.JSONException {
        boolean dark = root.has(preferDark ? "dark" : "light") ? preferDark : !preferDark;
        return new AnsiThemePalette(read(root.getJSONObject(dark ? "dark" : "light")), dark);
    }

    public int color(int slot) { return colors[slot]; }

    /** Contrast-relative tone recipes are shared with generated Android resource colors. */
    public int role(String name) {
        try {
            org.json.JSONArray recipe = GeneratedThemeRoles.DATA.getJSONObject(dark ? "dark" : "light").getJSONArray(name);
            String slot = recipe.getString(0);
            int index = java.util.Arrays.asList(SLOTS).indexOf(slot);
            if (index < 0) throw new IllegalArgumentException("Unknown ANSI slot: " + slot);
            int base = color(index);
            int[] span = dark ? GeneratedThemeRoles.DARK_SPAN : GeneratedThemeRoles.LIGHT_SPAN;
            int result = 0xff000000;
            for (int i = 0; i < 3; i++) {
                int shift = 16 - i * 8;
                int channel = (base >>> shift) & 255;
                if (recipe.length() == 4) {
                    int contrast = ((color(15) >>> shift) & 255) - ((color(0) >>> shift) & 255);
                    channel += Math.round(contrast * (recipe.getInt(i + 1) / (float) span[i]));
                }
                result |= Math.max(0, Math.min(255, channel)) << shift;
            }
            return result;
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
