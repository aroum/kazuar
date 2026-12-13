package io.github.aroum.kazuar.inputmethod.keyboard.internal;

import io.github.aroum.android.common.BackupStreams;
import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import io.github.aroum.kazuar.inputmethod.keyboard.KeyboardTheme;
import io.github.aroum.kazuar.inputmethod.latin.utils.DeviceProtectedUtils;
import org.json.JSONObject;

public class CustomThemeHelper {
    private static final String TAG = "CustomThemeHelper";

    private static String sCachedThemeJson = null;
    private static Boolean sCachedIsDark = null;
    private static ThemeColors sCachedColors = null;

    public static class ThemeColors {
        public int keyboardBackground;
        public int keyBackground;
        public int keyBackgroundPressed;
        public int keyTextColor;
        public int functionalKeyBackground;
        public int functionalKeyBackgroundPressed;
        public int functionalKeyTextColor;
        public int keyHintColor;
        public int keyDoubleTapHintColor;
        public int keyBorderColor;
        public int actionKeyBackground, actionKeyBackgroundPressed, overlayColor;
        public boolean isDark;
        public int menuBackground, menuSurface, menuText, menuSecondaryText, menuAccent;
        public int menuSelection, menuOutline, menuError, menuOnAccent, menuPositive;
    }

    public static synchronized void clearCache() {
        sCachedThemeJson = null;
        sCachedIsDark = null;
        sCachedColors = null;
    }

    private static JSONObject sBuiltIn;
    private static ThemeColors sBuiltInDark, sBuiltInLight;

    public static ThemeColors getActiveThemeColors(Context context) {
        final KeyboardTheme theme = KeyboardTheme.getKeyboardTheme(context);
        final int themeId = theme.mThemeId;
        if (themeId == KeyboardTheme.THEME_ID_CUSTOM) {
            ThemeColors custom = getCustomThemeColors(context);
            if (custom != null) return custom;
        }
        if (KeyboardTheme.isMaterialYou(themeId)) {
            return MaterialYouThemeHelper.getThemeColors(context, themeId);
        }
        boolean dark = MaterialYouThemeHelper.isDark(context, themeId);
        try {
            if (dark && (themeId == KeyboardTheme.THEME_ID_LXX_DARK_AMOLED
                    || themeId == KeyboardTheme.THEME_ID_LXX_AUTO_AMOLED)) {
                AnsiThemePalette palette = AnsiThemePalette.select(builtIn(context), true);
                ThemeColors colors = palette.resolve();
                colors.keyboardBackground = palette.role("background_amoled_black");
                colors.keyBackground = colors.keyboardBackground;
                colors.functionalKeyBackground = colors.keyboardBackground;
                return colors;
            }
            return builtInColors(context, dark);
        }
        catch (Exception failure) { throw new IllegalStateException("Invalid built-in ANSI theme", failure); }
    }

    private static synchronized ThemeColors builtInColors(Context context, boolean dark) throws Exception {
        ThemeColors cached = dark ? sBuiltInDark : sBuiltInLight;
        if (cached != null) return cached;
        ThemeColors colors = AnsiThemePalette.select(builtIn(context), dark).resolve();
        if (dark) sBuiltInDark = colors; else sBuiltInLight = colors;
        return colors;
    }

    private static synchronized JSONObject builtIn(Context context) throws Exception {
        if (sBuiltIn == null) {
            try (java.io.InputStream input = context.getResources().openRawResource(
                    io.github.aroum.kazuar.inputmethod.latin.R.raw.gruvbox_ansi)) {
                sBuiltIn = AnsiThemePalette.validate(new String(BackupStreams.readBounded(input, 64 * 1024),
                        java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        return sBuiltIn;
    }

    public static synchronized ThemeColors getCustomThemeColors(Context context) {
        int currentNightMode = context.getResources().getConfiguration().uiMode 
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        boolean isDark = (currentNightMode == android.content.res.Configuration.UI_MODE_NIGHT_YES);

        SharedPreferences prefs = DeviceProtectedUtils.getSharedPreferences(context);
        String themeJson = prefs.getString("pref_custom_theme_json", null);
        if (themeJson == null) {
            clearCache();
            return null;
        }

        if (sCachedColors != null && themeJson.equals(sCachedThemeJson) 
                && sCachedIsDark != null && sCachedIsDark == isDark) {
            return sCachedColors;
        }

        try {
            JSONObject obj = AnsiThemePalette.validate(themeJson);
            ThemeColors colors = AnsiThemePalette.select(obj, isDark).resolve();

            sCachedThemeJson = themeJson;
            sCachedIsDark = isDark;
            sCachedColors = colors;
            return colors;
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse custom theme JSON", e);
            return null;
        }
    }
}
