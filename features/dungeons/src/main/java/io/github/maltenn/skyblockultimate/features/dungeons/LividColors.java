package io.github.maltenn.skyblockultimate.features.dungeons;

import java.util.*;

enum LividColors {
    BLACK(0x000000), DARK_BLUE(0x0000aa), DARK_GREEN(0x00aa00), DARK_AQUA(0x00aaaa),
    DARK_RED(0xaa0000), DARK_PURPLE(0xaa00aa), GOLD(0xffaa00), GRAY(0xaaaaaa),
    DARK_GRAY(0x555555), BLUE(0x5555ff), GREEN(0x55ff55), AQUA(0x55ffff),
    RED(0xff5555), LIGHT_PURPLE(0xff55ff), YELLOW(0xffff55), WHITE(0xffffff);

    final int rgb;
    final String key;

    LividColors(int rgb) {
        this.rgb = rgb;
        key = name().toLowerCase(Locale.ROOT);
    }

    private static final LividColors[] PALETTE = values();

    static LividColors fromRgb(int rgb) {
        int best = Integer.MAX_VALUE;
        LividColors nearest = BLACK;
        for (var color : PALETTE) {
            if (color.rgb == rgb) return color;
            int r = ((rgb >> 16) & 255) - (color.rgb >> 16);
            int g = ((rgb >> 8) & 255) - ((color.rgb >> 8) & 255);
            int b = (rgb & 255) - (color.rgb & 255);
            int distance = r * r + g * g + b * b;
            if (distance < best) {
                best = distance;
                nearest = color;
            }
        }
        return nearest;
    }

    record Signal(String dye, Set<LividColors> accepted) {}

    private static final Map<String, Signal> BLOCKS = blocks();

    private static Map<String, Signal> blocks() {
        var blocks = new HashMap<String, Signal>();
        for (var signal : List.of(
                new Signal("red", Set.of(RED)), new Signal("yellow", Set.of(YELLOW)),
                new Signal("blue", Set.of(BLUE)), new Signal("white", Set.of(WHITE)),
                new Signal("black", Set.of(BLACK)), new Signal("lime", Set.of(GREEN)),
                new Signal("green", Set.of(DARK_GREEN)), new Signal("magenta", Set.of(LIGHT_PURPLE)),
                new Signal("pink", Set.of(LIGHT_PURPLE)), new Signal("purple", Set.of(DARK_PURPLE)),
                new Signal("light_blue", Set.of(AQUA)), new Signal("cyan", Set.of(DARK_AQUA)),
                new Signal("orange", Set.of(GOLD)), new Signal("brown", Set.of(GOLD, DARK_RED)),
                new Signal("light_gray", Set.of(GRAY)), new Signal("gray", Set.of(GRAY, DARK_GRAY)))) {
            for (String suffix : List.of("_wool", "_terracotta")) {
                blocks.put("minecraft:" + signal.dye() + suffix, signal);
            }
        }
        return Map.copyOf(blocks);
    }

    /** Name before "Livid" on the body. Source: SkyHanni DungeonLividFinder.kt, Skyblocker LividColor.java, Odin LividSolver.kt. */
    private static final Map<String, LividColors> NAMES = Map.of("Vendetta", WHITE, "Doctor", GRAY,
            "Crossed", LIGHT_PURPLE, "Purple", DARK_PURPLE, "Scream", BLUE, "Hockey", RED, "Arcade", YELLOW,
            "Smile", GREEN, "Frog", DARK_GREEN);

    static Optional<LividColors> ofBody(String name) {
        if (!name.endsWith(" Livid")) return Optional.empty();
        var match = LividPatterns.BODY.compiled().matcher(name);
        return match.matches() ? Optional.ofNullable(NAMES.get(match.group("name"))) : Optional.empty();
    }

    static Set<String> ids() { return BLOCKS.keySet(); }

    static Optional<Signal> forBlock(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(BLOCKS.get(id));
    }
}
