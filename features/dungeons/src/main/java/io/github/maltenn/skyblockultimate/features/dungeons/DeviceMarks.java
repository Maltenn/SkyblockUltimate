package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.Devices.*;

import io.github.maltenn.skyblockultimate.api.setting.ColorCode;
import io.github.maltenn.skyblockultimate.api.setting.Settings;
import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

record DeviceMarks(Vec3 target, Set<Vec3> hits, List<Vec3> left) {
    static final DeviceMarks EMPTY = new DeviceMarks(null, Set.of(), List.of());

    List<Shape> shapes(Settings settings) {
        List<Shape> out = new ArrayList<>();
        if (target != null) out.add(new Shape.Outline(box(target),
                ColorCode.of(settings.get(COLOR_TARGET), COLOR_TARGET), false, false));
        if (settings.get(MARKS_HIT)) {
            int color = ColorCode.of(settings.get(COLOR_HIT), COLOR_HIT);
            for (var p : hits) {
                if (out.size() == 16) break;
                if (!p.equals(target)) out.add(new Shape.Outline(box(p), color, true, false));
            }
        }
        int color = ColorCode.of(settings.get(COLOR_LEVER), COLOR_LEVER);
        for (var p : left) {
            if (out.size() == 8) break;
            out.add(new Shape.Outline(box(p), color, false, false));
        }
        return out;
    }

    /** Hit blocks are filled and the target is not. The word says which is which. */
    List<Shape.Label> words(Settings settings) {
        return target == null ? List.of() : List.of(Shape.Label.over(box(target), "Shoot",
                PuzzleSupport.color(settings.get(COLOR_TARGET), 0xFF9ECE6A)));
    }

    private static Box box(Vec3 p) { return Box.block((int) p.x(), (int) p.y(), (int) p.z()); }
}
