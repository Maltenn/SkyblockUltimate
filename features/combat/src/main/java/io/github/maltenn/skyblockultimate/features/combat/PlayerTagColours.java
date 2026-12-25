package io.github.maltenn.skyblockultimate.features.combat;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Minecraft's sixteen chat colours, in legacy code order. */
final class PlayerTagColours {
    static final String DEFAULT = "yellow";
    private static final Map<String, Integer> RGB = new LinkedHashMap<>();
    static {
        RGB.put("black", 0x000000);
        RGB.put("dark_blue", 0x0000AA);
        RGB.put("dark_green", 0x00AA00);
        RGB.put("dark_aqua", 0x00AAAA);
        RGB.put("dark_red", 0xAA0000);
        RGB.put("dark_purple", 0xAA00AA);
        RGB.put("gold", 0xFFAA00);
        RGB.put("gray", 0xAAAAAA);
        RGB.put("dark_gray", 0x555555);
        RGB.put("blue", 0x5555FF);
        RGB.put("green", 0x55FF55);
        RGB.put("aqua", 0x55FFFF);
        RGB.put("red", 0xFF5555);
        RGB.put("light_purple", 0xFF55FF);
        RGB.put("yellow", 0xFFFF55);
        RGB.put("white", 0xFFFFFF);
    }

    private PlayerTagColours() {}

    static String check(String colour) {
        String key = colour.toLowerCase(Locale.ROOT);
        if (!RGB.containsKey(key)) throw new IllegalArgumentException("No color \"" + colour + "\". Colors: " + String.join(", ", RGB.keySet()));
        return key;
    }

    static java.util.List<String> names() {
        return java.util.List.copyOf(RGB.keySet());
    }

    static int rgb(String colour) {
        return RGB.get(colour);
    }
}
