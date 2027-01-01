// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.personalization;

import android.content.SharedPreferences;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public final class BlockedWords {
    public static final String PREFERENCES_NAME = "blocked_suggestion_words";
    public static final int MAX_ENTRIES = 1024;
    private static final AtomicInteger GENERATION = new AtomicInteger();
    private final SharedPreferences mPreferences;

    public BlockedWords(final SharedPreferences preferences) {
        mPreferences = preferences;
    }

    public static int generation() {
        return GENERATION.get();
    }

    public static void invalidate() {
        GENERATION.incrementAndGet();
    }

    public boolean contains(final String word) {
        return mPreferences.contains(normalize(word));
    }

    public Set<String> words() {
        return mPreferences.getAll().keySet();
    }

    public boolean add(final String word) {
        final String normalized = normalize(word);
        if (normalized.isEmpty() || normalized.length() > 96
                || normalized.chars().anyMatch(character -> character < 32)) return false;
        if (!mPreferences.contains(normalized) && words().size() >= MAX_ENTRIES) return false;
        mPreferences.edit().putLong(normalized, 1).apply();
        invalidate();
        return true;
    }

    public void remove(final String word) {
        mPreferences.edit().remove(normalize(word)).apply();
        invalidate();
    }

    private static String normalize(final String word) {
        return Normalizer.normalize(word.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFC);
    }
}
