// SPDX-License-Identifier: GPL-3.0-only
package io.github.aroum.kazuar.inputmethod.latin.settings;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/** Reads a bounded OpenType name table without loading glyph data. */
final class FontMetadata {
    private static final int MAX_NAME_TABLE = 256 * 1024;
    private FontMetadata() {}

    static String name(File file) {
        try (RandomAccessFile input = new RandomAccessFile(file, "r")) {
            if (input.length() < 12) return null;
            input.seek(4);
            int count = input.readUnsignedShort();
            if (12L + 16L * count > input.length()) return null;
            for (int i = 0; i < count; i++) {
                input.seek(12L + 16L * i);
                int tag = input.readInt();
                input.readInt(); // checksum
                long offset = Integer.toUnsignedLong(input.readInt());
                long length = Integer.toUnsignedLong(input.readInt());
                if (tag != 0x6e616d65) continue; // name
                if (length < 6 || length > MAX_NAME_TABLE || offset + length > input.length()) return null;
                byte[] table = new byte[(int) length];
                input.seek(offset);
                input.readFully(table);
                return tableName(ByteBuffer.wrap(table));
            }
        } catch (IOException | IllegalArgumentException ignored) {
            // Missing or invalid optional metadata must not prevent using a valid font.
        }
        return null;
    }

    static String name(byte[] bytes) {
        if (bytes.length < 12) return null;
        ByteBuffer data = ByteBuffer.wrap(bytes);
        int count = u16(data, 4);
        if (12L + 16L * count > bytes.length) return null;
        for (int i = 0; i < count; i++) {
            int record = 12 + 16 * i;
            if (data.getInt(record) != 0x6e616d65) continue;
            long offset = Integer.toUnsignedLong(data.getInt(record + 8));
            long length = Integer.toUnsignedLong(data.getInt(record + 12));
            if (length < 6 || length > MAX_NAME_TABLE || offset + length > bytes.length) return null;
            return tableName(ByteBuffer.wrap(bytes, (int) offset, (int) length).slice());
        }
        return null;
    }

    private static int u16(ByteBuffer data, int offset) {
        return Short.toUnsignedInt(data.getShort(offset));
    }

    private static String tableName(ByteBuffer data) {
        int format = u16(data, 0), count = u16(data, 2), storage = u16(data, 4);
        if (format > 1 || 6L + 12L * count > data.limit()
                || storage < 6L + 12L * count || storage > data.limit()) return null;
        String best = null;
        int bestScore = -1;
        for (int i = 0; i < count; i++) {
            int record = 6 + 12 * i;
            int platform = u16(data, record), encoding = u16(data, record + 2);
            int language = u16(data, record + 4), id = u16(data, record + 6);
            int length = u16(data, record + 8), offset = storage + u16(data, record + 10);
            int priority = id == 4 ? 3 : id == 16 ? 2 : id == 1 ? 1 : 0;
            if (priority == 0 || length == 0 || length > 1024 || offset + length > data.limit()) continue;
            boolean unicode = platform == 0 || platform == 3 && (encoding == 0 || encoding == 1 || encoding == 10);
            if (!unicode && !(platform == 1 && encoding == 0)) continue;
            if (unicode && length % 2 != 0) continue;
            if (!unicode && !Charset.isSupported("x-MacRoman")) continue;
            Charset charset = unicode ? StandardCharsets.UTF_16BE : Charset.forName("x-MacRoman");
            byte[] text = new byte[length];
            ByteBuffer copy = data.duplicate();
            copy.position(offset);
            copy.get(text);
            String value = new String(text, charset).trim();
            if (value.isEmpty() || value.length() > 100
                    || value.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0xfffd)) continue;
            int score = priority * 10 + (unicode ? 2 : 0)
                    + (platform == 3 && language == 0x0409 || platform == 1 && language == 0 ? 1 : 0);
            if (score > bestScore) { bestScore = score; best = value; }
        }
        return best;
    }
}
