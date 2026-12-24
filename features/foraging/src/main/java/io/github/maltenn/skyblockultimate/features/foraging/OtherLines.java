package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.setting.Setting;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.value.ValueKey;
import io.github.maltenn.skyblockultimate.api.value.Values;

/** Lines of the world module that the player asked for. Ours on the Safari give way to them: two at once help nobody. */
final class OtherLines {
    /** Any line set by hand, such as /sbu area. */
    static final ValueKey<Boolean> GUIDE = ValueKey.of("world.guide_line_active", Boolean.class);
    /** There while the player hunts Fairy Souls and one is missing here. */
    static final ValueKey<Double> SOUL = ValueKey.of("world.fairy_souls_next_distance", Double.class);
    private static final Setting<Boolean> SOUL_LINE = Setting.toggle("world.fairy_souls.route", true);

    private OtherLines() {}

    static boolean drawn(Values values, Settings settings) {
        return values.get(GUIDE).orElse(false) || values.get(SOUL).isPresent() && settings.get(SOUL_LINE);
    }
}
