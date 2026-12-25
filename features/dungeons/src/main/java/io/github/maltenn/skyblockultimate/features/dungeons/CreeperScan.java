package io.github.maltenn.skyblockultimate.features.dungeons;

import static io.github.maltenn.skyblockultimate.features.dungeons.CreeperMatch.*;

import io.github.maltenn.skyblockultimate.api.world.*;
import java.util.*;

final class CreeperScan {
    static final String LANTERN = "minecraft:sea_lantern";
    static final String PRISMARINE = "minecraft:prismarine";
    static final Set<String> IDS = Set.of(LANTERN, PRISMARINE);
    static final String CREEPER = "minecraft:creeper";
    static final int HORIZONTAL = 32;
    static final int VERTICAL = 12;

    record Read(CreeperRoom room, String status) {}
    record Memory(Map<Vec3, Boolean> blocks) {
        static final Memory EMPTY = new Memory(Map.of());

        Memory {
            blocks = Map.copyOf(blocks);
        }

        Memory update(List<BlockSeen> rows) {
            Map<Vec3, Boolean> copy = null;
            for (var row : rows) {
                if (row.holder() != BlockSeen.Holder.PLACED || !IDS.contains(row.block())) continue;
                Boolean dark = PRISMARINE.equals(row.block());
                if (copy == null && dark.equals(blocks.get(row.position()))) continue;
                if (copy == null) copy = new HashMap<>(blocks);
                copy.put(row.position(), dark);
            }
            return copy == null ? this : new Memory(copy);
        }

        Memory change(BlockChanged event) {
            return observe(event.position(), event.to());
        }

        Memory observe(Vec3 position, String id) {
            var copy = new HashMap<>(blocks);
            if (IDS.contains(id)) copy.put(position, PRISMARINE.equals(id));
            else copy.remove(position);
            return new Memory(copy);
        }
    }

    static Read read(List<BodySeen> bodies, Vec3 player, Memory memory, RoomFrame frame) {
        if (frame == null) return read(bodies, player, memory);
        var endpoints = new TreeMap<Vec3, Boolean>(ORDER);
        memory.blocks().forEach((p, dark) -> {
            if (CreeperPlaces.inside(frame, p)) endpoints.put(p, dark);
        });
        return new Read(new CreeperRoom(CreeperPlaces.centre(frame), true,
                PuzzleRoom.world(frame, 15, 74, 15), endpoints), "reading");
    }

    static Read read(List<BodySeen> bodies, Vec3 player, Memory memory) {
        var endpoints = new TreeMap<Vec3, Boolean>(ORDER);
        endpoints.putAll(memory.blocks());
        var body = bodies.stream().filter(b -> CREEPER.equals(b.type()))
                .filter(b -> Math.abs(b.box().min().y() - Math.rint(b.box().min().y())) <= .1 + 1e-9)
                .filter(b -> endpoints.containsKey(base(b)))
                .min(Comparator.comparingDouble(b -> player.distanceTo(b.position()))).orElse(null);
        if (body != null) {
            Vec3 base = base(body);
            return new Read(new CreeperRoom(body.box().center(), true, base, endpoints), "reading");
        }
        Vec3 centre = crossing(endpoints.keySet());
        if (centre == null) return new Read(null, "no_creeper");
        return new Read(new CreeperRoom(centre, false, null, endpoints), "reading");
    }

    private static Vec3 base(BodySeen body) {
        Vec3 p = body.box().center();
        double bottom = body.box().min().y();
        double top = Math.rint(bottom);
        return new Vec3(Math.floor(p.x()), top - 1, Math.floor(p.z()));
    }

    private record Segment(Vec3 start, Vec3 direction) {
        Vec3 intersection(Segment other) {
            Vec3 u = direction;
            Vec3 v = other.direction;
            Vec3 w = diff(other.start, start);
            double a = dot(u, u), b = dot(u, v), c = dot(v, v);
            double det = a*c - b*b;
            if (det <= 0) return null;
            double s = (c*dot(u, w) - b*dot(v, w)) / det;
            double t = (b*dot(u, w) - a*dot(v, w)) / det;
            // Shared ends (and crossings right at a lantern) are not evidence of a centre.
            if (s < .05 || s > .95 || t < .05 || t > .95) return null;
            Vec3 p = along(start, u, s);
            Vec3 q = along(other.start, v, t);
            return p.distanceTo(q) <= .6 ? along(p, diff(q, p), .5) : null;
        }
    }

    private static final class Cluster {
        final Set<Segment> support = new HashSet<>();
        int count;
        Vec3 mean = new Vec3(0, 0, 0);

        void add(Segment a, Segment b, Vec3 point) {
            support.add(a);
            support.add(b);
            mean = along(mean, diff(point, mean), 1.0 / ++count);
        }
    }

    private static Vec3 crossing(Set<Vec3> positions) {
        var segments = new ArrayList<Segment>();
        var cells = new LinkedHashMap<Vec3, Cluster>();
        for (Vec3 a : positions) {
            for (Vec3 b : positions) {
                if (ORDER.compare(a, b) >= 0 || a.distanceTo(b) < 4) continue;
                var segment = new Segment(mid(a), diff(b, a));
                for (Segment other : segments) {
                    Vec3 p = segment.intersection(other);
                    if (p == null) continue;
                    Vec3 cell = new Vec3(Math.floor(p.x() / .75), Math.floor(p.y() / .75), Math.floor(p.z() / .75));
                    cells.computeIfAbsent(cell, key -> new Cluster()).add(segment, other, p);
                }
                segments.add(segment);
            }
        }
        return cells.values().stream().filter(c -> c.support.size() >= 3)
                .max(Comparator.comparingInt((Cluster c) -> c.count).thenComparingInt(c -> c.support.size()))
                .map(c -> c.mean).orElse(null);
    }
}
