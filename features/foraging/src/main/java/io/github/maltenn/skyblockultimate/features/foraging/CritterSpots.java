package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.skyblock.Islands;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class CritterSpots {
    static final int MERGE_BLOCKS = 4;
    static final int CHECK_BLOCKS = 5;
    private static final int CAP = 200;
    /** A listed place is where somebody stood, a few blocks beside the critter. */
    private static final int BESIDE = 5;
    /** Listed places are only for a player who met that critter lately: most visits are for something else. */
    static final long HUNTING_MS = 30 * 60_000;

    /** The same place however often it was seen, so that a sighting does not make it a new one. */
    record Spot(String island, CritterKind kind, int x, int y, int z, int seen, long lastSeen) {
        Vec3 position() { return new Vec3(x, y, z); }
        @Override public boolean equals(Object other) {
            return other instanceof Spot s && x == s.x && y == s.y && z == s.z && kind == s.kind && island.equals(s.island);
        }
        @Override public int hashCode() { return ((x * 31 + z) * 31 + y) * 31 + kind.ordinal(); }
        boolean matches(String world, CritterKind type) { return island.equals(world) && kind == type; }
    }

    private final List<Spot> spots = new ArrayList<>();
    private final Map<Spot, Long> checked = new HashMap<>();

    /** The places that come with the mod and have no own find beside them, for one island. */
    private List<Spot> listed = List.of();
    private String listedFor;

    /** Own finds only. */
    long count(String island) {
        long count = 0;
        for (var spot : spots) if (spot.island.equals(island)) count++;
        return count;
    }

    void learn(String island, CritterKind kind, Vec3 point, long now) {
        var old = closest(island, kind, point, MERGE_BLOCKS);
        if (old.isPresent()) {
            Spot s = old.get();
            checked.remove(s);
            spots.set(spots.indexOf(s), new Spot(island, kind, s.x, s.y, s.z, s.seen + 1, now));
        } else {
            insert(new Spot(island, kind, (int) Math.floor(point.x()), (int) Math.floor(point.y()),
                    (int) Math.floor(point.z()), 1, now));
        }
    }

    private void insert(Spot spot) {
        spots.add(spot);
        checked.remove(spot);
        listedFor = null;
        int count = 0;
        Spot oldest = null;
        for (Spot s : spots) {
            if (!s.matches(spot.island, spot.kind)) continue;
            count++;
            if (oldest == null || s.lastSeen < oldest.lastSeen) oldest = s;
        }
        if (count > CAP) {
            spots.remove(oldest);
            checked.remove(oldest);
        }
    }

    private List<Spot> listed(String island) {
        if (island.equals(listedFor)) return listed;
        var open = new ArrayList<Spot>();
        for (var kind : CritterKind.values()) {
            if (!kind.livesOn(island)) continue;
            var own = spots.stream().filter(s -> s.matches(island, kind)).map(Spot::position).toList();
            HuntPlaces.without(HuntPlaces.of(kind.id()), own, BESIDE).stream().limit(CAP - own.size()).forEach(p ->
                    open.add(new Spot(island, kind, (int) p.x(), (int) p.y(), (int) p.z(), 0, 0)));
        }
        listedFor = island;
        return listed = List.copyOf(open);
    }

    /** The listed places of the critters this player is after, so none for one who has met none. */
    private List<Spot> hunted(String island, long now) {
        var kinds = EnumSet.noneOf(CritterKind.class);
        for (var spot : spots) {
            if (spot.island.equals(island) && now - spot.lastSeen <= HUNTING_MS) kinds.add(spot.kind);
        }
        if (kinds.isEmpty()) return List.of();
        return listed(island).stream().filter(s -> kinds.contains(s.kind)).toList();
    }

    private Optional<Spot> closest(String island, CritterKind kind, Vec3 point, double range) {
        return spots.stream().filter(s -> s.matches(island, kind) && s.position().distanceTo(point) <= range)
                .min(Comparator.comparingDouble(s -> s.position().distanceTo(point)));
    }

    void caught(String island, CritterKind kind, Vec3 feet, long now) {
        closest(island, kind, feet, 8).or(() -> hunted(island, now).stream()
                        .filter(s -> s.kind == kind && s.position().distanceTo(feet) <= 8)
                        .min(Comparator.comparingDouble(s -> s.position().distanceTo(feet))))
                .ifPresent(s -> checked.put(s, now));
    }

    /** The player was as near to it as a known way leads. */
    void checked(Spot spot, long now) { checked.put(spot, now); }

    void check(String island, Vec3 feet, Set<CritterKind> seenNear, long now) {
        check(island, feet, s -> seenNear.contains(s.kind), now);
    }

    void check(String island, Vec3 feet, Predicate<Spot> occupied, long now) {
        check(spots, island, feet, occupied, now);
        check(hunted(island, now), island, feet, occupied, now);
    }

    private void check(List<Spot> places, String island, Vec3 feet, Predicate<Spot> occupied, long now) {
        for (var s : places) {
            if (s.island.equals(island) && s.position().distanceTo(feet) <= CHECK_BLOCKS && !occupied.test(s)) {
                checked.put(s, now);
            }
        }
    }

    List<Spot> next(String island, Vec3 feet, Set<CritterKind> kinds, int limit, double range,
            long recheckMs, long now) {
        if (spots.isEmpty()) return List.of();
        return Stream.concat(spots.stream(), hunted(island, now).stream())
                .filter(s -> s.island.equals(island) && kinds.contains(s.kind))
                .filter(s -> !checked.containsKey(s) || now - checked.get(s) >= recheckMs)
                .filter(s -> s.position().distanceTo(feet) <= range)
                .sorted(Comparator.comparingDouble(s -> s.position().distanceTo(feet))).limit(limit).toList();
    }

    String encode() {
        return spots.stream().map(s -> s.island + "|" + s.kind.id() + "|" + s.x + "," + s.y + "," + s.z
                + "|" + s.seen + "|" + s.lastSeen).collect(Collectors.joining("\n"));
    }

    int decode(String data) {
        spots.clear();
        checked.clear();
        listedFor = null;
        int bad = 0;
        for (String line : data.lines().toList()) {
            try {
                String[] parts = line.split("\\|", -1);
                if (parts.length != 5) throw new IllegalArgumentException();
                var kind = CritterKind.valueOf(parts[1].toUpperCase(Locale.ROOT));
                String[] xyz = parts[2].split(",", -1);
                int seen = Integer.parseInt(parts[3]);
                long time = Long.parseLong(parts[4]);
                if (kind == CritterKind.LOTUM || !kind.livesOn(parts[0]) || xyz.length != 3 || seen < 1 || time < 0) throw new IllegalArgumentException();
                insert(new Spot(Islands.id(parts[0]), kind, Integer.parseInt(xyz[0]), Integer.parseInt(xyz[1]),
                        Integer.parseInt(xyz[2]), seen, time));
            } catch (IllegalArgumentException invalid) {
                bad++;
            }
        }
        return bad;
    }
}
