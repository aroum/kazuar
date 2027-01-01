// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.keyboard;

import android.content.SharedPreferences;

public final class TouchCalibration {
    public static final String PREFERENCES_NAME = "touch_calibration";
    private static final int MIN_SAMPLES = 12;
    private static final int MAX_WEIGHT = 48;
    private static final int UNITS_PER_KEY = 10_000;
    private static final int MAX_OFFSET = 1_500;
    private static final int MAX_SAMPLE = 3_500;
    private static final int OFFSET_BITS = 12;
    private static final int OFFSET_MASK = (1 << OFFSET_BITS) - 1;

    private final SharedPreferences mPreferences;

    public TouchCalibration(final SharedPreferences preferences) {
        mPreferences = preferences;
    }

    public synchronized void observe(final String profile, final int code, final int dx,
            final int dy, final int width, final int height) {
        if (width <= 0 || height <= 0) return;
        final int x = normalized(dx, width);
        final int y = normalized(dy, height);
        if (Math.abs(x) > MAX_SAMPLE || Math.abs(y) > MAX_SAMPLE) return;
        final String key = key(profile, code);
        final long previous = mPreferences.getLong(key, 0);
        final int count = sampleCount(previous);
        final int weight = Math.min(count, MAX_WEIGHT - 1);
        final int averageX = (offsetX(previous) * weight + x) / (weight + 1);
        final int averageY = (offsetY(previous) * weight + y) / (weight + 1);
        mPreferences.edit().putLong(key, pack(Math.min(count + 1, MAX_WEIGHT), averageX, averageY))
                .apply();
    }

    public int offsetX(final String profile, final int code, final int width) {
        final long value = mPreferences.getLong(key(profile, code), 0);
        return sampleCount(value) < MIN_SAMPLES ? 0 : pixels(offsetX(value), width);
    }

    public int offsetY(final String profile, final int code, final int height) {
        final long value = mPreferences.getLong(key(profile, code), 0);
        return sampleCount(value) < MIN_SAMPLES ? 0 : pixels(offsetY(value), height);
    }

    public synchronized void reset() {
        mPreferences.edit().clear().apply();
    }

    private static int normalized(final int offset, final int size) {
        return (int) Math.max(-UNITS_PER_KEY, Math.min(UNITS_PER_KEY,
                (long) offset * UNITS_PER_KEY / size));
    }

    private static int pixels(final int offset, final int size) {
        return Math.round((float) offset * size / UNITS_PER_KEY);
    }

    private static String key(final String profile, final int code) {
        return profile + ":" + code;
    }

    private static long pack(final int count, final int x, final int y) {
        return ((long) count << (2 * OFFSET_BITS))
                | ((long) (clamp(x) + MAX_OFFSET) << OFFSET_BITS)
                | (clamp(y) + MAX_OFFSET);
    }

    private static int clamp(final int value) {
        return Math.max(-MAX_OFFSET, Math.min(MAX_OFFSET, value));
    }

    private static int sampleCount(final long packed) {
        return (int) (packed >>> (2 * OFFSET_BITS));
    }

    private static int offsetX(final long packed) {
        return (int) ((packed >>> OFFSET_BITS) & OFFSET_MASK) - MAX_OFFSET;
    }

    private static int offsetY(final long packed) {
        return (int) (packed & OFFSET_MASK) - MAX_OFFSET;
    }
}
