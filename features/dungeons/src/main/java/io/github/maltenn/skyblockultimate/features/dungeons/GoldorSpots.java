package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.Kind;
import java.util.*;

final class GoldorSpots {
    record Mark(Vec3 block, Kind kind) {}
    record Spot(Mark mark, Vec3 position, long seen) {}

    private final Map<Vec3, Spot> open = new LinkedHashMap<>();
    private final Map<Kind, LineMatcher> tagMatchers = new EnumMap<>(Kind.class);
    /** What a tag says, null for all others: the crowd's tags come back unchanged several times a second. */
    private final TextMemo<Kind> kinds = new TextMemo<>(text -> {
        for (var entry : tagMatchers.entrySet()) {
            if (entry.getValue().matches(text)) return entry.getKey();
        }
        return null;
    });
    private Vec3 player;

    void read(List<NameTag> tags, Vec3 feet, long now) {
        player = feet;
        Set<Vec3> present = new HashSet<>();
        kinds.begin(Kind.TERMINAL.tag.compiled(), Kind.LEVER.tag.compiled(), Kind.DEVICE.tag.compiled());
        for (var kind : Kind.values()) tagMatchers.put(kind, new LineMatcher(kind.tag));
        for (var tag : tags) {
            var kind = kinds.get(tag.text());
            if (kind == null) continue;
            var p = tag.position();
            var block = new Vec3(Math.floor(p.x()), Math.floor(p.y()), Math.floor(p.z()));
            present.add(block);
            open.put(block, new Spot(new Mark(block, kind), p, now));
        }
        open.values().removeIf(s -> !present.contains(s.mark.block)
                && (distance(s) <= 40 || now - s.seen >= 30_000));
    }

    double distance(Spot spot) { return spot.position.distanceTo(player); }

    List<Spot> nearest(Set<Kind> kinds, long limit) {
        return open.values().stream().filter(s -> kinds.contains(s.mark.kind))
                .sorted(Comparator.comparingDouble(this::distance)).limit(limit).toList();
    }

    static List<Shape> shapes(List<Spot> spots) {
        List<Shape> shapes = new ArrayList<>();
        for (var spot : spots) {
            var kind = spot.mark.kind;
            shapes.add(new Shape.Outline(Box.around(spot.position, 1, 1), kind.color, false, false));
            shapes.add(new Shape.Label(spot.position.add(0, 0.6, 0), kind.label, kind.color, false, true));
        }
        return shapes;
    }
}
