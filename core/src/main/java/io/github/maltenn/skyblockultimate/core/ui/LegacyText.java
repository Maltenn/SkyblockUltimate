package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import io.github.maltenn.skyblockultimate.api.ui.Span;
import java.util.ArrayList;
import java.util.List;

/**
 * Turns text with the game's {@code §} formatting codes (as SkyBlock writes item names, the
 * sidebar and chat) into {@link Span}s. Colours {@code 0-9 a-f}, bold {@code l} and reset
 * {@code r} are kept; obfuscated, strikethrough, underline and italic are dropped for now.
 */
public final class LegacyText {
    private static final int[] PALETTE = {
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    };

    private LegacyText() {
    }

    public static List<Span> parse(String text) {
        List<Span> spans = new ArrayList<>();
        StringBuilder run = new StringBuilder();
        ColorRef color = null;
        boolean bold = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(++i));
                int digit = Character.digit(code, 16);
                ColorRef nextColor = color;
                boolean nextBold = bold;
                if (digit >= 0) {
                    nextColor = ColorRef.rgb(PALETTE[digit]);
                    nextBold = false; // a colour code resets formatting in the game
                } else if (code == 'l') {
                    nextBold = true;
                } else if (code == 'r') {
                    nextColor = null;
                    nextBold = false;
                }
                if (!java.util.Objects.equals(nextColor, color) || nextBold != bold) {
                    flush(spans, run, color, bold);
                    color = nextColor;
                    bold = nextBold;
                }
            } else {
                run.append(c);
            }
        }
        flush(spans, run, color, bold);
        return spans;
    }

    /** The text without formatting codes. */
    public static String strip(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 1 < text.length()) {
                i++;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static void flush(List<Span> spans, StringBuilder run, ColorRef color, boolean bold) {
        if (!run.isEmpty()) {
            spans.add(new Span(run.toString(), color, bold));
            run.setLength(0);
        }
    }
}
