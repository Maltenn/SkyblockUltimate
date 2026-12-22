package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import java.util.Locale;

enum RelicKind {
    GREEN("Green", 49, 44, 0x55FF55),
    PURPLE("Purple", 54, 41, 0xAA00AA),
    BLUE("Blue", 59, 44, 0x55FFFF),
    ORANGE("Orange", 57, 42, 0xFFAA00),
    RED("Red", 51, 42, 0xFF5555);

    final String id = name().toLowerCase(Locale.ROOT);
    final String item = name() + "_KING_RELIC";
    final String label;
    final Box block;
    final int rgb;

    RelicKind(String label, int x, int z, int rgb) {
        this.label = label;
        block = Box.block(x, 7, z);
        this.rgb = rgb;
    }
}
