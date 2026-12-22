package io.github.maltenn.skyblockultimate.platform.ui;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.BitSet;

/**
 * The characters a TrueType font has, read from its {@code cmap} table (format 4, which covers the
 * basic plane). {@link UiFonts} sends every other character to the game's font itself, so the UI
 * font definitions need no fallback to it: with one, the game went through its whole character set
 * again for each of them while loading.
 */
final class FontCoverage {
    private static final int CMAP = 0x636D6170;

    private FontCoverage() {
    }

    /** The font's characters; an unreadable font counts as plain ASCII. */
    static BitSet read(String resource) {
        try (InputStream in = FontCoverage.class.getResourceAsStream(resource)) {
            if (in != null) {
                return read(in.readAllBytes());
            }
        } catch (IOException | RuntimeException e) {
            // ASCII below: the letters and digits every UI font has.
        }
        BitSet ascii = new BitSet();
        ascii.set(' ', '~' + 1);
        return ascii;
    }

    static BitSet read(byte[] font) {
        ByteBuffer in = ByteBuffer.wrap(font);
        int tables = in.getShort(4);
        for (int t = 0; t < tables; t++) {
            int entry = 12 + 16 * t;
            if (in.getInt(entry) == CMAP) {
                return characters(in, in.getInt(entry + 8));
            }
        }
        throw new IllegalArgumentException("no cmap table");
    }

    private static BitSet characters(ByteBuffer in, int cmap) {
        int subtables = in.getShort(cmap + 2);
        for (int s = 0; s < subtables; s++) {
            int table = cmap + in.getInt(cmap + 4 + 8 * s + 4);
            if (in.getShort(table) == 4) {
                return segments(in, table);
            }
        }
        throw new IllegalArgumentException("no format 4 subtable");
    }

    private static BitSet segments(ByteBuffer in, int table) {
        BitSet found = new BitSet();
        int twice = in.getShort(table + 6) & 0xFFFF;
        int ends = table + 14;
        int starts = ends + twice + 2;
        int deltas = starts + twice;
        int offsets = deltas + twice;
        for (int i = 0; i < twice; i += 2) {
            int end = in.getShort(ends + i) & 0xFFFF;
            int delta = in.getShort(deltas + i);
            int offset = in.getShort(offsets + i) & 0xFFFF;
            int start = in.getShort(starts + i) & 0xFFFF;
            for (int c = start; c <= end && c != 0xFFFF; c++) {
                int glyph = offset == 0 ? c : in.getShort(offsets + i + offset + 2 * (c - start)) & 0xFFFF;
                if (glyph != 0 && (glyph + delta & 0xFFFF) != 0) {
                    found.set(c);
                }
            }
        }
        return found;
    }
}
