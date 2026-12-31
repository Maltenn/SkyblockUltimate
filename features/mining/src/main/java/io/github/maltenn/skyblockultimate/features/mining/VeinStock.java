package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.feature.Feature;
import io.github.maltenn.skyblockultimate.api.feature.FeatureContext;
import io.github.maltenn.skyblockultimate.api.feature.SharedReading;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.api.world.BlockMined;
import io.github.maltenn.skyblockultimate.api.world.PlayerPosition;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.api.world.VisibleBlocks;
import java.time.InstantSource;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Which veins of the Glacite Tunnels have nothing left right now: the one the player is about to finish, and places in
 * full view without a block to mine. Only blocks in the player's sight count, so it never knows what lies behind a wall,
 * nor that something came back there. For the commission route and the gem veins, whichever of them is on.
 */
final class VeinStock implements Feature {
    static final SharedReading<VeinStock> READING = new SharedReading<>(VeinStock::new);

    /** A vein lies this close to its place ({@link TunnelSpots#NEAR}, and a little for its size). */
    static final int NEAR = 10;
    /** Fewer blocks in sight than this are no vein to walk to. */
    static final int FEW = 4;
    /** The next vein comes up when this one lasts about this long at the player's own pace. */
    private static final int AHEAD_SECONDS = 8;
    private static final int MOST_LEFT = 12;
    /** So many more than that have to be in sight again before the vein counts as good again. */
    private static final int BACK = 6;
    /** Empty places looked at in one go. */
    private static final int LOOKS = 3;
    private static final long PACE_MILLIS = 20_000;
    /** How long a vein that is back is still known as one that was empty. */
    private static final long REMEMBER_MILLIS = 60_000;
    /** Every material that has places in the Tunnels, with its blocks. */
    private static final Map<String, Set<String>> BLOCKS = BlockTable.ROWS.stream()
            .filter(r -> r.islands().contains(MiningTab.DWARVEN_MINES))
            .filter(r -> r.gem().isPresent() || r.category() == BlockTable.Category.GLACITE_METAL
                    || r.category() == BlockTable.Category.GLACITE)
            .collect(Collectors.groupingBy(BlockTable.Row::name,
                    Collectors.mapping(BlockTable.Row::vanillaId, Collectors.toUnmodifiableSet())));

    private static final class Empty {
        final String material;
        Vec3 at;
        long until;

        Empty(String material) { this.material = material; }
    }

    /** What the player mines now. */
    private static final class Pocket {
        final String material;
        final Deque<Long> times = new ArrayDeque<>();
        Vec3 anchor, last;
        int mined;
        boolean low;

        Pocket(String material, Vec3 at) {
            this.material = material;
            anchor = last = at;
        }

        /** So few blocks that it is time to know the next place. */
        int few() {
            long span = times.getLast() - times.getFirst();
            double pace = span <= 0 ? 0 : (times.size() - 1) * 1000. / span;
            return (int) Math.clamp(Math.ceil(pace * AHEAD_SECONDS), FEW - 1, MOST_LEFT);
        }
    }

    private record Miss(int times, long at) {}

    private final List<Empty> empty = new ArrayList<>();
    private final Map<Vec3, Miss> misses = new HashMap<>();
    private Values values;
    private PlayerPosition player;
    private VisibleBlocks sight;
    private InstantSource clock;
    private Pocket pocket;
    private long changes;

    @Override
    public void activate(FeatureContext context) {
        values = context.service(Values.class);
        player = context.service(PlayerPosition.class);
        sight = context.service(VisibleBlocks.class);
        clock = context.service(InstantSource.class);
        context.own(values.observe(SkyblockValues.SERVER, ignored -> forget()));
        context.on(BlockMined.class, event -> mined(event.block(), event.position()));
        context.scheduler().every(10, this::look);
    }

    private void forget() {
        empty.clear();
        misses.clear();
        pocket = null;
        changes++;
    }

    /** Goes up whenever another vein may be the right one now. */
    long changes() { return changes; }

    /** When the vein at this place should be back, also for a minute after that. Empty while it is not known as mined out. */
    OptionalLong backAt(String material, Vec3 place) {
        Empty found = find(material, place);
        return found == null ? OptionalLong.empty() : OptionalLong.of(found.until);
    }

    /** Nothing is known to be mined out. */
    boolean allGood() { return empty.isEmpty(); }

    boolean out(String material, Vec3 place) {
        Empty found = find(material, place);
        return found != null && found.until > clock.millis();
    }

    /** Where the player is mining this now, as long as there is enough left. */
    Optional<Vec3> here(String material) {
        return pocket == null || pocket.low || pocket.mined < 3 || !pocket.material.equals(material)
                ? Optional.empty() : Optional.of(pocket.anchor);
    }

    private Empty find(String material, Vec3 place) {
        Empty best = null;
        for (Empty e : empty) {
            if (e.material.equals(material) && e.at.distanceTo(place) <= NEAR && (best == null || e.until > best.until)) best = e;
        }
        return best;
    }

    /** Metals and Glacite come back after two and three minutes, gems after three: docs/game/guides/glacite-tunnels.md. */
    static long regrowth(String material) {
        return material.equals("Umber") || material.equals("Tungsten") ? 120_000 : 180_000;
    }

    private static String material(String block, String area) {
        if (!MiningPatterns.GLACITE.compiled().matcher(area).matches()) return null;
        return BlockTable.lookup(block, MiningTab.DWARVEN_MINES, area).map(BlockTable.Row::name)
                .filter(BLOCKS::containsKey).orElse(null);
    }

    private void mined(String block, Vec3 at) {
        if (!MiningTab.DWARVEN_MINES.equals(values.get(SkyblockValues.ISLAND).orElse(""))) return;
        String material = material(block, values.get(SkyblockValues.AREA).orElse(""));
        if (material == null) return;
        long now = clock.millis();
        if (pocket == null || !pocket.material.equals(material) || pocket.last.distanceTo(at) > 2 * NEAR) {
            pocket = new Pocket(material, at);
        }
        pocket.last = at;
        pocket.mined++;
        if (pocket.anchor.distanceTo(at) > NEAR) pocket.anchor = at;
        if (pocket.mined == 3) changes++;
        pocket.times.add(now);
        while (now - pocket.times.getFirst() > PACE_MILLIS) pocket.times.removeFirst();
    }

    private void look() {
        long now = clock.millis();
        if (empty.removeIf(e -> e.until + REMEMBER_MILLIS <= now)) changes++;
        Vec3 feet = player.available() ? player.feet().orElse(null) : null;
        if (feet == null) return;
        if (pocket != null && (now - pocket.times.getLast() > PACE_MILLIS || pocket.last.distanceTo(feet) > NEAR + 4)) {
            pocket = null;
            changes++;
        }
        if (pocket != null && pocket.mined >= 3) {
            int few = pocket.few();
            count(pocket.material, pocket.last, few + BACK).ifPresent(left -> {
                boolean low = left <= few || pocket.low && left < few + BACK;
                if (low) mark(pocket.material, pocket.last, now);
                else if (pocket.low) unmark(pocket.material, pocket.last);
                if (low != pocket.low) changes++;
                pocket.low = low;
            });
        }
        // Empty places the player comes past again: blocks in sight prove that one is back. Two veins can lie side by side,
        // so one that is still empty must not hide the next.
        int looks = 0;
        for (var places = empty.iterator(); places.hasNext() && looks < LOOKS;) {
            Empty e = places.next();
            if (e.at.distanceTo(feet) > NEAR || pocket != null && pocket.material.equals(e.material)
                    && pocket.last.distanceTo(e.at) <= 2 * NEAR) continue;
            looks++;
            if (count(e.material, e.at, FEW + 2).orElse(0) == FEW + 2) {
                places.remove();
                changes++;
            }
        }
    }

    /** Looks whether the place a guide leads to still has something, once the player stands in front of it. */
    void check(String material, Vec3 place) {
        Vec3 feet = player.available() ? player.feet().orElse(null) : null;
        if (feet == null || feet.distanceTo(place) > NEAR) {
            misses.remove(place);
            return;
        }
        if (!BLOCKS.containsKey(material) || out(material, place) || pocket != null && pocket.material.equals(material)
                && pocket.last.distanceTo(place) <= 2 * NEAR || !sight.clearTo(feet, place.add(0, 1, 0))) return;
        long now = clock.millis();
        Miss before = misses.get(place);
        // Two guides may ask for the same place.
        if (before != null && now - before.at < 400) return;
        OptionalInt left = count(material, place, FEW);
        if (left.isEmpty()) return;
        if (left.getAsInt() >= FEW) {
            misses.remove(place);
            return;
        }
        int times = before == null ? 1 : before.times + 1;
        // Not at the first look: the player may just be coming round the corner.
        if (times < 3) {
            misses.put(place, new Miss(times, now));
            return;
        }
        misses.remove(place);
        mark(material, place, now);
        changes++;
    }

    private OptionalInt count(String material, Vec3 middle, int enough) {
        return sight.inSight(BLOCKS.get(material), middle, NEAR, enough);
    }

    private void mark(String material, Vec3 at, long now) {
        Empty e = find(material, at);
        if (e == null) empty.add(e = new Empty(material));
        e.at = at;
        e.until = now + regrowth(material);
    }

    private void unmark(String material, Vec3 at) {
        empty.removeIf(e -> e.material.equals(material) && e.at.distanceTo(at) <= NEAR);
    }

    /**
     * The places worth going to: those with something left, else the one that is back first.
     *
     * @param goal where the player is being led for this material, or null. A place that just came back does not turn
     *     them round on the way there
     */
    <T> List<T> worth(String material, List<T> places, Function<T, Vec3> at, Vec3 goal) {
        long now = clock.millis();
        List<T> fresh = new ArrayList<>(), back = new ArrayList<>();
        T soonest = null;
        long least = Long.MAX_VALUE;
        boolean underway = false;
        for (T place : places) {
            Vec3 p = at.apply(place);
            OptionalLong until = backAt(material, p);
            if (until.isEmpty()) {
                fresh.add(place);
                underway |= p.equals(goal);
            } else if (until.getAsLong() <= now) back.add(place);
            else if (until.getAsLong() < least) {
                least = until.getAsLong();
                soonest = place;
            }
        }
        if (!underway) fresh.addAll(back);
        return !fresh.isEmpty() ? fresh : soonest == null ? List.of() : List.of(soonest);
    }
}
