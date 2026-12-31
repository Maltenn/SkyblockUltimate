package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextMemo;
import io.github.maltenn.skyblockultimate.api.world.*;
import io.github.maltenn.skyblockultimate.features.dungeons.GoldorBoard.Kind;
import java.util.*;

final class GoldorSpots {
    /** @param place null when no known task stands there */
    record Mark(Vec3 block, Kind kind, GoldorPlaces.Place place) {
        String name(int section) { return place == null ? kind.label : place.name(section); }

        /** Tags of a later section are there early. Without a known place or section, everything counts. */
        boolean in(int section) { return place == null || section == 0 || place.section() == section; }
    }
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
    private long last;

    void read(List<NameTag> tags, Vec3 feet, long now) {
        player = feet;
        last = now;
        Set<Vec3> present = new HashSet<>();
        kinds.begin(Kind.TERMINAL.tag.compiled(), Kind.LEVER.tag.compiled(), Kind.DEVICE.tag.compiled());
        for (var kind : Kind.values()) tagMatchers.put(kind, new LineMatcher(kind.tag));
        for (var tag : tags) {
            var kind = kinds.get(tag.text());
            if (kind == null) continue;
            var p = tag.position();
            var block = new Vec3(Math.floor(p.x()), Math.floor(p.y()), Math.floor(p.z()));
            present.add(block);
            var old = open.get(block);
            var mark = old != null && old.mark.kind == kind ? old.mark : new Mark(block, kind, GoldorPlaces.at(p, kind));
            open.put(block, new Spot(mark, p, now));
        }
        open.values().removeIf(s -> !present.contains(s.mark.block)
                && (distance(s) <= 40 || now - s.seen >= 30_000));
    }

    double distance(Spot spot) { return spot.position.distanceTo(player); }

    List<Spot> nearest(Set<Kind> kinds, long limit) {
        return open.values().stream().filter(s -> kinds.contains(s.mark.kind))
                .sorted(Comparator.comparingDouble(this::distance)).limit(limit).toList();
    }

    /** Open tasks of this section, by kind and number. */
    List<Mark> open(int section) {
        return open.values().stream().map(Spot::mark).filter(m -> m.place != null && m.place.section() == section)
                .sorted(Comparator.comparing(Mark::kind).thenComparing(m -> m.place.number())).toList();
    }

    /** Every open task with a known place, for {@link BossJobs}. */
    List<BossJobs.Open> tasks(int section) {
        return open.values().stream().filter(s -> s.mark.place != null).map(s -> new BossJobs.Open(s.mark.place.section(),
                s.mark.kind, s.mark.place.number(), s.mark.name(section), distance(s))).toList();
    }

    /** Those whose tag the last reading still had, not the ones remembered from afar. */
    List<Mark> inSight(int section) {
        return open(section).stream().filter(m -> open.get(m.block).seen == last).toList();
    }

    /** The open task closest to the player that can be done now, or null. */
    Spot next(int section) {
        return open.values().stream().filter(s -> s.mark.in(section)).min(Comparator.comparingDouble(this::distance)).orElse(null);
    }

    static List<Shape> shapes(List<Spot> spots, int section) {
        List<Shape> shapes = new ArrayList<>();
        for (var spot : spots) {
            var kind = spot.mark.kind;
            shapes.add(new Shape.Outline(Box.around(spot.position, 1, 1), kind.color, false, false));
            // Which one it is helps to share them out; "Terminal" alone the game's own tag says already.
            if (spot.mark.place != null) shapes.add(new Shape.Label(spot.position.add(0, 0.6, 0), spot.mark.name(section), kind.color, false, true));
        }
        return shapes;
    }
}
