package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

/** How one placed mark looks. {@code rgb} -1 and empty words follow the mark's kind. */
record RoomMarkLook(int rgb, String shape, String size) {
    static final RoomMarkLook PLAIN = new RoomMarkLook(-1, "", "");
    static final List<String> SHAPES = List.of("edges", "box", "flat", "name");
    static final List<String> SIZES = List.of("small", "normal", "large");
    static final Map<String, Integer> COLORS = colors();

    private static Map<String, Integer> colors() {
        var names = new LinkedHashMap<String, Integer>();
        names.put("blue", 0x7AA2F7);
        names.put("aqua", 0x55FFFF);
        names.put("green", 0x55FF55);
        names.put("yellow", 0xFFFF55);
        names.put("orange", 0xFFAA00);
        names.put("red", 0xFF5555);
        names.put("pink", 0xFF55FF);
        names.put("white", 0xFFFFFF);
        return Collections.unmodifiableMap(names);
    }

    RoomMarkLook {
        if (rgb < -1 || rgb > 0xFFFFFF || !shape.isEmpty() && !SHAPES.contains(shape) || !size.isEmpty() && !SIZES.contains(size))
            throw new IllegalArgumentException("Invalid mark look");
    }

    String hex() { return rgb < 0 ? "" : String.format(Locale.ROOT, "%06X", rgb); }

    /** Six hex digits, with or without #, or empty for the usual colour. */
    static int color(String hex) {
        String digits = hex.startsWith("#") ? hex.substring(1) : hex;
        if (digits.isEmpty()) return -1;
        if (!digits.matches("[0-9a-fA-F]{6}")) throw new IllegalArgumentException("Not a colour: " + hex);
        return Integer.parseInt(digits, 16);
    }

    static int kindColor(String kind) {
        return switch (kind) {
            case "chest" -> 0xff659fff;
            case "essence" -> 0xffb48bff;
            case "lever" -> 0xff868aff;
            case "item" -> 0xff73caff;
            case "bat" -> 0xffce9aff;
            case RoomMark.WARP -> 0xff4fe3c1;
            case RoomMark.KEY, RoomMark.KEYHOLE -> 0xffff6b7a;
            default -> 0xff537fff;
        };
    }
}
