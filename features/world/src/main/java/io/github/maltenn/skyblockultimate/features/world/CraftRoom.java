package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

/** Geometry from SkyHanni CraftRoomHolographicMob.kt, pending a live hit check. */
final class CraftRoom {
    private CraftRoom() {}

    private static final double WALL = -116.5;
    private static final Map<String, String> TYPES = Map.of("minecraft:zombie", "Zombie",
            "minecraft:slime", "Slime", "minecraft:cave_spider", "Cave Spider");
    static final Set<String> WATCH = TYPES.keySet();

    static boolean inside(Vec3 p) {
        return p != null && p.x() >= -117 && p.x() <= -108 && p.y() >= 51 && p.y() <= 58
                && p.z() >= -128 && p.z() <= -106;
    }

    static Box reflect(Box box) {
        Vec3 a = box.min(), b = box.max();
        return new Box(new Vec3(a.x(), a.y(), 2 * WALL - b.z()), new Vec3(b.x(), b.y(), 2 * WALL - a.z()));
    }

    record Key(int id, Vec3 min, Vec3 max, String label) {}

    record Mark(int id, Box box, String label) {
        Key key() { return new Key(id, tenths(box.min()), tenths(box.max()), label); }

        private static Vec3 tenths(Vec3 v) {
            return new Vec3(Math.round(v.x() * 10), Math.round(v.y() * 10), Math.round(v.z() * 10));
        }

        void draw(List<Shape> shapes) {
            shapes.add(new Shape.Outline(box, 0xC055D8F0, false, false));
            if (!label.isEmpty()) {
                var center = box.center();
                shapes.add(new Shape.Label(new Vec3(center.x(), box.max().y() + .5, center.z()),
                        label, 0xFFFFFFFF, false, false));
            }
        }
    }

    static List<Mark> marks(Vec3 feet, List<BodySeen> bodies, List<Mob> nearby, boolean names, boolean health) {
        var candidates = new ArrayList<BodySeen>();
        for (var body : bodies)
            if (WATCH.contains(body.type()) && inside(body.position()) && body.position().z() <= WALL)
                candidates.add(body);
        candidates.sort(Comparator.comparingDouble(b -> b.position().distanceTo(feet)));
        var marks = new ArrayList<Mark>();
        for (var body : candidates) {
            if (marks.size() == 16) break;
            String text = names || health ? label(body, nearby, names, health) : "";
            marks.add(new Mark(body.id(), reflect(body.box()), text));
        }
        return marks;
    }

    private static String label(BodySeen body, List<Mob> nearby, boolean names, boolean health) {
        String name = TYPES.get(body.type());
        long hp = body.health().isPresent() ? Math.round(body.health().getAsDouble()) : -1;
        for (var mob : nearby) {
            if (mob.id() != body.id()) continue;
            if (!mob.name().isBlank()) name = mob.name();
            hp = mob.health().orElse(hp);
            break;
        }
        if (!health || hp < 0) return names ? name : "";
        return (names ? name + " · " : "") + hp + "❤";
    }
}
