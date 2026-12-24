package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;

/** The line of the world module that the player asked for, such as /sbu area. Ours give way: two at once help nobody. */
final class OtherLines {
    static final ValueKey<Boolean> GUIDE = ValueKey.of("world.guide_line_active", Boolean.class);

    private OtherLines() {}

    static boolean byHand(Values values) { return values.get(GUIDE).orElse(false); }
}
