package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.Locale;

enum RelicKind {
    GREEN("Green", 49, 44, 0x55FF55, new Vec3(20.5, 6.5, 94.5)),
    PURPLE("Purple", 54, 41, 0xAA00AA, new Vec3(56.5, 8.5, 132.5)),
    BLUE("Blue", 59, 44, 0x55FFFF, new Vec3(91.5, 6.5, 94.5)),
    ORANGE("Orange", 57, 42, 0xFFAA00, new Vec3(90.5, 6.5, 56.5)),
    RED("Red", 51, 42, 0xFF5555, new Vec3(22.5, 6.5, 59.5));

    final String id = name().toLowerCase(Locale.ROOT);
    final String item = name() + "_KING_RELIC";
    final String label;
    final Box block;
    final int rgb;
    /** Where it appears after Necron, beside the statue of its colour. */
    final Vec3 spot;

    RelicKind(String label, int x, int z, int rgb, Vec3 spot) {
        this.label = label;
        block = Box.block(x, 7, z);
        this.rgb = rgb;
        this.spot = spot;
    }
}
