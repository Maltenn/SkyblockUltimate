package io.github.maltenn.skyblockultimate.api.setting;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Colors as text: the one reader for every {@link Setting#color color setting}, used by the settings screen and by the
 * features. Takes {@code AARRGGBB}, {@code RRGGBB}, both also with a {@code #}, and the usual names ("red",
 * "Light blue").
 */
@Experimental
public final class ColorCode {
    /** A color with a name a player knows. */
    public record Named(String name, int rgb) {
    }

    private static final int OPAQUE = 0xFF;

    /** The colors the settings screen offers. */
    private static final List<Named> OFFERED = List.of(new Named("Red", 0xFF5555), new Named("Orange", 0xFFAA00),
            new Named("Yellow", 0xFFFF55), new Named("Green", 0x55FF55), new Named("Dark green", 0x00AA00),
            new Named("Aqua", 0x55FFFF), new Named("Light blue", 0x7DCFFF), new Named("Blue", 0x5599FF),
            new Named("Purple", 0xAA00AA), new Named("Pink", 0xFF55FF), new Named("White", 0xFFFFFF),
            new Named("Gray", 0xAAAAAA));

    /** More names that are understood when typed, without spaces. */
    private static final Map<String, Integer> OTHER = Map.ofEntries(Map.entry("gold", 0xFFAA00),
            Map.entry("lime", 0x55FF55), Map.entry("lightgreen", 0x55FF55), Map.entry("cyan", 0x55FFFF),
            Map.entry("turquoise", 0x55FFFF), Map.entry("violet", 0xAA00AA), Map.entry("darkpurple", 0xAA00AA),
            Map.entry("magenta", 0xFF55FF), Map.entry("lightpurple", 0xFF55FF), Map.entry("grey", 0xAAAAAA),
            Map.entry("lightgray", 0xD0D0D0), Map.entry("lightgrey", 0xD0D0D0), Map.entry("darkgray", 0x555555),
            Map.entry("darkgrey", 0x555555), Map.entry("darkred", 0xAA0000), Map.entry("darkblue", 0x0000AA),
            Map.entry("darkaqua", 0x00AAAA), Map.entry("teal", 0x00AAAA), Map.entry("brown", 0x8B5A2B),
            Map.entry("black", 0x000000));

    private ColorCode() {
    }

    /** The named colors to choose from, in the order to show them. */
    public static List<Named> offered() {
        return OFFERED;
    }

    /** The color as {@code AARRGGBB}, if it is one. Six digits and names are opaque. */
    public static OptionalInt parse(String text) {
        return parse(text, OPAQUE);
    }

    /** @param alpha how opaque six digits and names are, 0 to 255; eight digits say it themselves */
    public static OptionalInt parse(String text, int alpha) {
        // Read with every redraw, so a code costs no garbage.
        int from = 0;
        int to = text.length();
        while (from < to && text.charAt(from) <= ' ') {
            from++;
        }
        while (to > from && text.charAt(to - 1) <= ' ') {
            to--;
        }
        int digits = from < to && text.charAt(from) == '#' ? from + 1 : from;
        int length = to - digits;
        if (length == 6 || length == 8) {
            int value = 0;
            int at = digits;
            for (int digit; at < to && (digit = digit(text.charAt(at))) >= 0; at++) {
                value = value << 4 | digit;
            }
            if (at == to) {
                return OptionalInt.of(length == 6 ? alpha << 24 | value : value);
            }
        }
        return digits == from ? named(text.substring(from, to), alpha) : OptionalInt.empty();
    }

    private static int digit(char c) {
        return c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'f' ? c - 'a' + 10 : c >= 'A' && c <= 'F' ? c - 'A' + 10 : -1;
    }

    private static OptionalInt named(String text, int alpha) {
        String name = plain(text);
        if (name.isEmpty()) {
            return OptionalInt.empty();
        }
        for (Named color : OFFERED) {
            if (plain(color.name()).equals(name)) {
                return OptionalInt.of(alpha << 24 | color.rgb());
            }
        }
        Integer rgb = OTHER.get(name);
        return rgb == null ? OptionalInt.empty() : OptionalInt.of(alpha << 24 | rgb);
    }

    private static String plain(String name) {
        return name.toLowerCase(Locale.ROOT).replace(" ", "").replace("_", "").replace("-", "");
    }

    /** The color, or {@code fallback} for what is none. */
    public static int of(String text, int fallback) {
        return parse(text).orElse(fallback);
    }

    /** The value of a color setting as a color: its default for what is none. */
    public static int of(String value, Setting<String> setting) {
        return of(value, setting, OPAQUE);
    }

    /** @param alpha how opaque six digits and names are, 0 to 255 */
    public static int of(String value, Setting<String> setting, int alpha) {
        OptionalInt read = parse(value, alpha);
        return read.isPresent() ? read.getAsInt() : parse(setting.defaultValue(), alpha).orElse(0xFFFFFFFF);
    }

    /** What a color is called, if it is one of {@link #offered()}, however see-through. */
    public static Optional<String> nameOf(int argb) {
        for (Named color : OFFERED) {
            if (color.rgb() == (argb & 0xFFFFFF)) {
                return Optional.of(color.name());
            }
        }
        return Optional.empty();
    }

    /** The code to store for {@code rgb} in place of the default {@code standard}: as see-through as that. */
    public static String code(int rgb, String standard) {
        String usual = standard.strip();
        boolean eight = (usual.startsWith("#") ? usual.length() - 1 : usual.length()) == 8;
        return eight ? String.format(Locale.ROOT, "%08X", of(usual, -1) & 0xFF000000 | rgb & 0xFFFFFF)
                : String.format(Locale.ROOT, "%06X", rgb & 0xFFFFFF);
    }
}
