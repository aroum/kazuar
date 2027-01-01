// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.personalization;

import android.content.SharedPreferences;

import java.util.Locale;
import java.util.Map;

public final class AppWordUsage {
    public static final String PREFERENCES_NAME = "app_word_usage";
    private static final int MAX_ENTRIES = 1024;
    private static final int MAX_COUNT = 4;
    private static final long DECAY_DAYS = 14;

    private final SharedPreferences mPreferences;

    public AppWordUsage(final SharedPreferences preferences) {
        mPreferences = preferences;
    }

    public synchronized void record(final Locale locale, final String app, final String word,
            final long day) {
        if (app == null || app.isEmpty() || word.isEmpty() || word.length() > 96) return;
        final String key = key(locale, app, word);
        final long previous = mPreferences.getLong(key, 0);
        final SharedPreferences.Editor editor = mPreferences.edit();
        if (previous == 0) {
            final Map<String, ?> entries = mPreferences.getAll();
            if (entries.size() >= MAX_ENTRIES) {
                String oldestKey = null;
                long oldest = Long.MAX_VALUE;
                for (final Map.Entry<String, ?> entry : entries.entrySet()) {
                    if (entry.getValue() instanceof Long && (Long) entry.getValue() < oldest) {
                        oldest = (Long) entry.getValue();
                        oldestKey = entry.getKey();
                    }
                }
                if (oldestKey != null) editor.remove(oldestKey);
            }
        }
        editor.putLong(key, day * 8 + Math.min(MAX_COUNT, count(previous, day) + 1)).apply();
    }

    public int bonus(final Locale locale, final String app, final String word, final long day) {
        if (app == null || app.isEmpty()) return 0;
        return 10_000 * count(mPreferences.getLong(key(locale, app, word), 0), day);
    }

    private static int count(final long value, final long day) {
        final long age = Math.max(0, day - value / 8);
        return Math.max(0, (int) (value % 8) - (int) Math.min(MAX_COUNT, age / DECAY_DAYS));
    }

    private static String key(final Locale locale, final String app, final String word) {
        return locale.toLanguageTag() + ":" + app + ":" + word.toLowerCase(locale);
    }
}
