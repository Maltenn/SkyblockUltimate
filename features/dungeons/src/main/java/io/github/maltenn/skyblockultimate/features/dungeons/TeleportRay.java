package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.*;
import java.util.*;
import java.util.function.ToDoubleFunction;

final class TeleportRay {
    static final double WIDTH = .9;

    static List<Pad> along(Layout layout, Vec3 from, Look look, Set<Pad> exclude) {
        double angle = Math.toRadians(look.yaw());
        double x = -Math.sin(angle), z = Math.cos(angle);
        ToDoubleFunction<Pad> forward = p -> (p.x() + .5 - from.x()) * x + (p.z() + .5 - from.z()) * z;
        return layout.pads().stream().filter(p -> !exclude.contains(p) && forward.applyAsDouble(p) >= 2)
                .filter(p -> Math.abs((p.x() + .5 - from.x()) * z - (p.z() + .5 - from.z()) * x) <= WIDTH)
                .sorted(Comparator.comparingDouble(forward)).toList();
    }
}
