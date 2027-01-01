// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.personalization;

import android.content.SharedPreferences;

import java.util.Locale;
import java.util.Map;

public final class PendingWords {
    public static final String PREFERENCES_NAME = "pending_history_words";
    private static final int MAX_ENTRIES = 512;
    private static final long MAX_AGE_SECONDS = 30L * 24 * 60 * 60;

    private final SharedPreferences mPreferences;

    public PendingWords(final SharedPreferences preferences) {
        mPreferences = preferences;
    }

    public synchronized boolean confirm(final Locale locale, final String word, final long now,
            final boolean explicit) {
        final String key = key(locale, word);
        final long previous = mPreferences.getLong(key, -1);
        if (explicit || (previous >= 0 && now > previous && now - previous <= MAX_AGE_SECONDS)) {
            mPreferences.edit().remove(key).apply();
            return true;
        }
        if (previous == now) return false;

        final SharedPreferences.Editor editor = mPreferences.edit();
        final Map<String, ?> entries = mPreferences.getAll();
        if (previous < 0 && entries.size() >= MAX_ENTRIES) {
            String oldestKey = null;
            long oldestTime = Long.MAX_VALUE;
            for (final Map.Entry<String, ?> entry : entries.entrySet()) {
                if (entry.getValue() instanceof Long && (Long) entry.getValue() < oldestTime) {
                    oldestTime = (Long) entry.getValue();
                    oldestKey = entry.getKey();
                }
            }
            if (oldestKey != null) editor.remove(oldestKey);
        }
        editor.putLong(key, now).apply();
        return false;
    }

    public synchronized void forget(final Locale locale, final String word) {
        mPreferences.edit().remove(key(locale, word)).apply();
    }

    private static String key(final Locale locale, final String word) {
        return locale.toLanguageTag() + ":" + word;
    }
}
