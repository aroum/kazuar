// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings;

import io.github.aroum.android.common.SfntFonts;
import java.io.File;
import java.io.IOException;

final class FontMetadata {
    private static final int MAX_NAME_TABLE = 256 * 1024;

    private FontMetadata() {}

    static String name(File file) {
        SfntFonts.NameSelector best = new SfntFonts.NameSelector(FontMetadata::rank, FontMetadata::label);
        try {
            SfntFonts.readNames(file, MAX_NAME_TABLE, best);
            return best.name();
        } catch (IOException | IllegalArgumentException ignored) {
            return null;
        }
    }

    static String name(byte[] bytes) {
        SfntFonts.NameSelector best = new SfntFonts.NameSelector(FontMetadata::rank, FontMetadata::label);
        try {
            SfntFonts.readNames(bytes, MAX_NAME_TABLE, best);
            return best.name();
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static int rank(SfntFonts.NameRecord record) {
        int priority = record.displayNamePriority();
        if (priority == 0) return 0;
        int platform = record.platform();
        boolean english = (platform == 3 && record.language() == 0x0409)
                || (platform == 1 && record.language() == 0);
        return priority * 10 + (record.isUnicode() ? 2 : 0) + (english ? 1 : 0);
    }

    private static String label(SfntFonts.NameRecord record) {
        if (record.contents().remaining() > 1024) return null;
        String decoded = record.decodeStandard();
        if (decoded == null) return null;
        String candidate = decoded.trim();
        if (candidate.length() > 100
                || candidate.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0xfffd)) return null;
        return candidate;
    }
}
