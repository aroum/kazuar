// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.personalization;

import android.content.SharedPreferences;

import java.util.Locale;
import java.util.Map;

public final class CorrectionRejections {
    public static final String PREFERENCES_NAME = "correction_rejections";
    private static final int MAX_ENTRIES = 512;
    private static final long DECAY_SECONDS = 14L * 24 * 60 * 60;

    private final SharedPreferences mPreferences;

    public CorrectionRejections(final SharedPreferences preferences) {
        mPreferences = preferences;
    }

    public synchronized void record(final Locale locale, final String typed,
            final String replacement, final long now) {
        if (typed.isEmpty() || replacement.isEmpty() || typed.equals(replacement)
                || typed.length() > 96 || replacement.length() > 96) return;
        final String key = key(locale, typed, replacement);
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
        final int count = Math.min(2, 1 + activeCount(previous, now));
        editor.putLong(key, now * 4 + count).apply();
    }

    public int getCount(final Locale locale, final String typed, final String replacement,
            final long now) {
        return activeCount(mPreferences.getLong(key(locale, typed, replacement), 0), now);
    }

    private static int activeCount(final long value, final long now) {
        final long age = Math.max(0, now - value / 4);
        return Math.max(0, (int) (value % 4) - (int) Math.min(2, age / DECAY_SECONDS));
    }

    private static String key(final Locale locale, final String typed, final String replacement) {
        return locale.toLanguageTag() + ":" + typed.length() + ":" + typed + replacement;
    }
}
