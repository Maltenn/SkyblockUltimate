package io.github.maltenn.skyblockultimate.features.world;

import java.util.regex.Pattern;

/** Colours typed as text. Read on every redraw, so the expression is compiled once. */
final class HexColor {
    private static final Pattern DIGITS = Pattern.compile("[0-9a-fA-F]{6}(?:[0-9a-fA-F]{2})?");

    private HexColor() {}

    static boolean valid(String hex) {
        return DIGITS.matcher(hex).matches();
    }

    /** RRGGBB or AARRGGBB, with or without a #. Anything else gives the fallback, which must be valid. */
    static int parse(String text, String fallback) {
        String hex = text.strip();
        if (hex.startsWith("#")) hex = hex.substring(1);
        if (!valid(hex)) hex = fallback;
        return Integer.parseUnsignedInt(hex.length() == 6 ? "FF" + hex : hex, 16);
    }
}
