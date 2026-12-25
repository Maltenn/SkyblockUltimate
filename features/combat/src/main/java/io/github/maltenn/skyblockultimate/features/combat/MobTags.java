package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Box;
import io.github.maltenn.skyblockultimate.api.world.Look;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Edit;
import io.github.maltenn.skyblockultimate.api.world.NameTagText.Tag;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/** Which floating names belong to which mobs, and what the player aims at. */
final class MobTags {
    private static final double EYES = 1.62, SIDE = 1.5, UP = 4, REACH = 32, AIM_GROWTH = 0.3;

    private MobTags() {}

    /** Names of the chosen mobs, tag id to text. A tag that could also belong to another mob is left out. */
    static Map<Integer, String> of(List<Mob> mobs, List<NameTag> tags, Predicate<Mob> chosen) {
        var result = new HashMap<Integer, String>();
        Set<Integer> shared = new HashSet<>();
        for (Mob mob : mobs) {
            boolean pick = chosen.test(mob);
            for (NameTag tag : tags) {
                // The place first: comparing numbers costs less than comparing texts.
                if (!over(mob.position(), tag.position()) || !mob.lines().contains(tag.text())) continue;
                if (pick) result.put(tag.id(), tag.text());
                else shared.add(tag.id());
            }
        }
        result.keySet().removeAll(shared);
        return result;
    }

    private static boolean over(Vec3 mob, Vec3 tag) {
        return tag.y() >= mob.y() && tag.y() <= mob.y() + UP
                && Math.hypot(tag.x() - mob.x(), tag.z() - mob.z()) <= SIDE;
    }

    /** Hides a tag only while it still reads as it did: a mob that was just hurt shows at once. */
    static Optional<Edit> hide(Map<Integer, String> hidden, Tag tag) {
        String text = hidden.get(tag.entityId());
        return text != null && text.strip().equals(tag.plain().strip()) ? Optional.of(Edit.hide()) : Optional.empty();
    }

    /** The nearest mob under the crosshair, or -1. */
    static int aimed(PlayerPosition player, List<Mob> mobs) {
        var feet = player.feet().orElse(null);
        var look = player.look().orElse(null);
        if (feet == null || look == null) return -1;
        var eye = feet.add(0, EYES, 0);
        var way = direction(look);
        int best = -1;
        double nearest = REACH;
        for (Mob mob : mobs) {
            if (mob.box().isEmpty()) continue;
            double at = enter(eye, way, mob.box().get(), AIM_GROWTH);
            if (at < nearest) {
                nearest = at;
                best = mob.id();
            }
        }
        return best;
    }

    static Vec3 direction(Look look) {
        double yaw = Math.toRadians(look.yaw()), pitch = Math.toRadians(look.pitch());
        return new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
    }

    /** Blocks along the ray until it enters the box, infinite when it misses. */
    static double enter(Vec3 eye, Vec3 way, Box box) {
        return enter(eye, way, box, 0);
    }

    /** The same for a box that is {@code grow} larger on every side. Called for every mob, so it makes nothing. */
    static double enter(Vec3 eye, Vec3 way, Box box, double grow) {
        Vec3 min = box.min(), max = box.max();
        double near = 0, far = Double.POSITIVE_INFINITY;
        for (int i = 0; i < 3; i++) {
            double from = i == 0 ? eye.x() : i == 1 ? eye.y() : eye.z();
            double along = i == 0 ? way.x() : i == 1 ? way.y() : way.z();
            double low = (i == 0 ? min.x() : i == 1 ? min.y() : min.z()) - grow;
            double high = (i == 0 ? max.x() : i == 1 ? max.y() : max.z()) + grow;
            if (Math.abs(along) < 1e-9) {
                if (from < low || from > high) return Double.POSITIVE_INFINITY;
                continue;
            }
            double a = (low - from) / along, b = (high - from) / along;
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near <= far ? near : Double.POSITIVE_INFINITY;
    }

    /** Distance from a point to the line between two others. */
    static double toLine(Vec3 point, Vec3 a, Vec3 b) {
        double x = b.x() - a.x(), y = b.y() - a.y(), z = b.z() - a.z();
        double length = x * x + y * y + z * z;
        double t = length == 0 ? 0 : ((point.x() - a.x()) * x + (point.y() - a.y()) * y
                + (point.z() - a.z()) * z) / length;
        t = Math.clamp(t, 0, 1);
        double dx = point.x() - a.x() - x * t, dy = point.y() - a.y() - y * t, dz = point.z() - a.z() - z * t;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
