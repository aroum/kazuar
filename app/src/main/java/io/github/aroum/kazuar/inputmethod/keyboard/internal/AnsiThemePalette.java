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

    /** Component-wise neutral ramps preserve Gruvbox's warm gray tones in both modes. */
    public int neutral(int redStep, int greenStep, int blueStep) {
        int[] steps = {redStep, greenStep, blueStep};
        int[] span = dark ? new int[]{195, 179, 138} : new int[]{191, 185, 145};
        int result = 0xff000000;
        for (int i = 0; i < 3; i++) {
            int shift = 16 - 8 * i;
            int bg = (colors[0] >>> shift) & 255;
            int fg = (colors[15] >>> shift) & 255;
            int channel = bg + Math.round((fg - bg) * (steps[i] / (float) span[i]));
            result |= Math.max(0, Math.min(255, channel)) << shift;
        }
        return result;
    }

    public CustomThemeHelper.ThemeColors resolve() {
        CustomThemeHelper.ThemeColors c = new CustomThemeHelper.ThemeColors();
        c.isDark = dark;
        c.keyboardBackground = color(0);
        c.keyBackground = dark ? neutral(20,16,14) : neutral(16,22,21);
        c.keyBackgroundPressed = dark ? neutral(40,33,29) : neutral(38,45,38);
        c.functionalKeyBackground = dark ? neutral(10,8,7) : c.keyBackgroundPressed;
        c.functionalKeyBackgroundPressed = c.keyBackgroundPressed;
        c.keyTextColor = dark ? color(15) : neutral(211,201,159);
        c.functionalKeyTextColor = dark ? neutral(173,156,121) : color(15);
        c.keyHintColor = color(4);
        c.keyDoubleTapHintColor = color(11);
        c.keyBorderColor = dark ? neutral(-11,-8,-7) : neutral(62,67,52);
        c.menuBackground = color(0);
        c.menuSurface = c.keyBackground;
        c.menuText = color(15);
        c.menuSecondaryText = dark ? neutral(149,134,107) : neutral(149,149,115);
        c.menuAccent = color(12);
        c.menuSelection = c.keyBackgroundPressed;
        c.menuOutline = color(7);
        c.menuError = color(9);
        c.menuPositive = color(10);
        c.menuOnAccent = color(0);
        return c;
    }
}
