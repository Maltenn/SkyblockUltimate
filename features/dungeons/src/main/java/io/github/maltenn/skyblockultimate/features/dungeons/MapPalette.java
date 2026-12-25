package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.MapColors.*;

import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import java.util.*;

/** Semantic fills for the modern card. State and text use theme tones. */
final class MapPalette {
    static final ColorRef EMPTY = ColorRef.argb(0);
    static final ColorRef INK = ColorRef.rgb(0x080C14);
    static final List<ColorRef> DEFAULTS = Arrays.stream(Kind.values()).map(MapPalette::fill).toList();

    static ColorRef fill(Kind kind) { return ColorRef.rgb(rgb(kind)); }

    /** What the player typed, else ours. */
    static ColorRef fill(Kind kind, String text) {
        return text.length() == 6 && text.chars().allMatch(HexFormat::isHexDigit)
                ? ColorRef.rgb(Integer.parseInt(text, 16)) : fill(kind);
    }

    static String hex(Kind kind) { return HexFormat.of().withUpperCase().toHexDigits(rgb(kind), 6); }

    private static int rgb(Kind kind) {
        return switch (kind) {
            case ENTRANCE -> 0x28735F;
            case NORMAL -> 0x795640;
            case PUZZLE -> 0x774CAC;
            case TRAP -> 0xB65A29;
            case MINIBOSS -> 0xAC852C;
            case FAIRY -> 0xBB618D;
            case BLOOD -> 0xA53648;
            case UNOPENED -> 0x35435A;
        };
    }

    static ColorRef door(Edge edge) {
        return switch (edge) {
            // Black cannot be seen on the card. Amber is "needs a key" on the door itself too.
            case WITHER -> ColorRef.rgb(0xFFB347);
            case BLOOD -> ColorRef.rgb(0xF34D56);
            case FAIRY -> fill(Kind.FAIRY);
            default -> ColorRef.rgb(0x91ABCB);
        };
    }
}
