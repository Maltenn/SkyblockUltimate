package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.TeleportPads.*;
import java.util.*;
import java.util.function.ToDoubleFunction;

final class TeleportRay {
    /** How far the look may pass beside a pad. Source: Odin TPMazeSolver.kt, which narrows live this way. */
    static final double MARGIN = .75;
    private static final double REACH = 32;

    static List<Pad> along(Layout layout, Vec3 from, Look look, Set<Pad> exclude) {
        double angle = Math.toRadians(look.yaw());
        double x = -Math.sin(angle), z = Math.cos(angle);
        ToDoubleFunction<Pad> forward = p -> (p.x() + .5 - from.x()) * x + (p.z() + .5 - from.z()) * z;
        return layout.pads().stream().filter(p -> !exclude.contains(p) && forward.applyAsDouble(p) >= 2)
                .filter(p -> hits(p, from, x, z))
                .sorted(Comparator.comparingDouble(forward)).toList();
    }

    private static boolean hits(Pad pad, Vec3 from, double x, double z) {
        double min = 0, max = REACH;
        double[] step = {x, z}, start = {from.x(), from.z()}, low = {pad.x() - MARGIN, pad.z() - MARGIN};
        for (int i = 0; i < 2; i++) {
            double high = low[i] + 1 + 2 * MARGIN;
            if (Math.abs(step[i]) < 1e-9) {
                if (start[i] < low[i] || start[i] > high) return false;
                continue;
            }
            double a = (low[i] - start[i]) / step[i], b = (high - start[i]) / step[i];
            min = Math.max(min, Math.min(a, b));
            max = Math.min(max, Math.max(a, b));
        }
        return min <= max;
    }
}
