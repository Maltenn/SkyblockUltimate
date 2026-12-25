package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.CarriedBlock;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Mobs;
import io.github.maltenn.skyblockultimate.api.world.Shape;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Outlines for {@link Zealots}: what an Enderman carries tells a special or chest Zealot from the crowd. */
final class ZealotMarks {
    /** Source: SkyHanni MobHighlight.kt, Skyblocker TheEnd.java. */
    static final String SPECIAL = "minecraft:end_portal_frame";
    /** Source: SkyHanni MobHighlight.kt. */
    static final String CHEST = "minecraft:ender_chest";
    static final Set<String> BLOCKS = Set.of(SPECIAL, CHEST);
    static final int MAX = 30;
    private static final double ROOM = 0.1;

    private ZealotMarks() {}

    static List<Shape> read(Mobs mobs, Settings settings) {
        List<Shape> shapes = new ArrayList<>();
        Set<Integer> carriers = new HashSet<>();
        int special = ColorCode.of(settings.get(Zealots.SPECIAL_COLOR), Zealots.SPECIAL_COLOR);
        for (CarriedBlock carried : mobs.carriedBlocks()) {
            carriers.add(carried.id());
            boolean rare = carried.block().equals(SPECIAL);
            if (shapes.size() >= MAX) continue;
            if (settings.get(rare ? Zealots.SPECIAL_BOX : Zealots.CHEST_BOX)) {
                shapes.add(new Shape.Outline(carried.box().grow(ROOM),
                        rare ? special : ColorCode.of(settings.get(Zealots.CHEST_COLOR), Zealots.CHEST_COLOR), false, false));
            }
            // A line to one behind a wall would give away where it is.
            if (rare && carried.inSight() && settings.get(Zealots.SPECIAL_LINE)) {
                shapes.add(new Shape.Lead(carried.box().center(), special));
            }
        }
        if (!settings.get(Zealots.PLAIN_BOX)) return shapes;
        int plain = ColorCode.of(settings.get(Zealots.PLAIN_COLOR), Zealots.PLAIN_COLOR);
        for (Mob mob : mobs.nearby()) {
            if (shapes.size() >= MAX) break;
            if (mob.box().isPresent() && !carriers.contains(mob.id())
                    && Zealots.NAME.compiled().matcher(mob.name()).matches()) {
                shapes.add(new Shape.Outline(mob.box().get().grow(ROOM), plain, false, false));
            }
        }
        return shapes;
    }
}
