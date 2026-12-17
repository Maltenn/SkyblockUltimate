package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.BlockBroken;
import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** One fight. Only the timing samples survive a change of world. */
final class GlyphTracker {
    static final String BEACON = "minecraft:beacon";

    record Glyph(Vec3 block, long seenAt, long deadline) {
        Vec3 center() { return block.add(.5, .5, .5); }
        double left(long now) { return Math.max(0, deadline - now) / 1000.0; }
    }

    sealed interface Event {}
    record Carried(Vec3 position) implements Event {}
    record Thrown(Vec3 position) implements Event {}
    record Placed(Glyph glyph) implements Event {}
    record Cleared(double secondsLeft) implements Event {}
    record Missed() implements Event {}
    record Gone() implements Event {}
    record Snapshot(String state, List<Glyph> glyphs, List<List<Vec3>> trails, boolean held, List<Event> events) {}

    static final class Timing {
        private final List<Long> samples = new ArrayList<>();

        void observe(long millis) {
            if (samples.size() == 5) samples.removeFirst();
            samples.add(millis);
        }

        boolean learned() { return !samples.isEmpty(); }

        long lifetime(long fallback) {
            if (!learned()) return fallback;
            var sorted = samples.stream().sorted().toList();
            int n = sorted.size();
            return Math.clamp((sorted.get((n - 1) / 2) + sorted.get(n / 2)) / 2, 3000L, 8000L);
        }
    }

    private final Timing timing;
    private final Set<Vec3> baseline = new HashSet<>();
    private Set<Vec3> previous;
    private final Map<Vec3, Glyph> active = new LinkedHashMap<>();
    private final Map<Integer, List<Vec3>> trails = new HashMap<>();
    private final Map<Vec3, Long> breaks = new HashMap<>();
    private Set<Integer> stands = Set.of();
    private boolean held;
    private long linkUntil = Long.MIN_VALUE;
    private long fallback = 5000;
    private long range = 12;

    GlyphTracker(Timing timing) {
        this.timing = timing;
    }

    void configure(long tenths, long linkRange) {
        fallback = tenths * 100;
        range = linkRange;
    }

    long lifetime() { return timing.lifetime(fallback); }

    void broken(BlockBroken event) {
        if (!BEACON.equals(event.block())) return;
        active.keySet().stream().filter(p -> p.distanceTo(event.position()) <= 1)
                .min(Comparator.comparingDouble(event.position()::distanceTo))
                .ifPresent(p -> breaks.put(p, event.atMillis()));
    }

    Snapshot update(Optional<Mob> ownBoss, List<BlockSeen> blocks, Optional<Vec3> player, long now) {
        var events = new ArrayList<Event>();
        if (ownBoss.isEmpty()) {
            active.clear();
            trails.clear();
            breaks.clear();
            baseline.clear();
            previous = null;
            stands = Set.of();
            held = false;
            linkUntil = Long.MIN_VALUE;
            return new Snapshot("none", List.of(), List.of(), false, List.of());
        }
        Mob boss = ownBoss.get();
        Vec3 origin = player.orElse(boss.position());
        boolean carrying = blocks.stream().anyMatch(b -> BEACON.equals(b.block())
                && b.holder() == BlockSeen.Holder.CARRIED && b.entity().orElse(-1) == boss.id());
        if (carrying && !held) events.add(new Carried(boss.position()));
        if (!carrying && held) linkUntil = now + 3000;
        held = carrying;

        var flying = new HashSet<Integer>();
        var placed = new HashSet<Vec3>();
        for (var block : blocks) {
            if (!BEACON.equals(block.block())) continue;
            Vec3 p = block.position();
            if (block.holder() == BlockSeen.Holder.PLACED) placed.add(p);
            if (block.holder() != BlockSeen.Holder.WORN || block.entity().isEmpty()) continue;
            int id = block.entity().getAsInt();
            flying.add(id);
            if (!stands.contains(id) && (p.distanceTo(boss.position()) <= range || now <= linkUntil)) {
                events.add(new Thrown(p));
                trails.put(id, new ArrayList<>());
            }
            var trail = trails.get(id);
            if (trail != null) {
                if (trail.size() == 20) trail.removeFirst();
                trail.add(p);
            }
        }
        stands = flying;
        resolve(placed, now, events);
        // Retain the final airborne sample through the read in which the block replaces the stand.
        if (previous == null) {
            baseline.addAll(placed);
        } else {
            for (var p : placed) {
                if (baseline.contains(p) || previous.contains(p)) continue;
                if (p.distanceTo(boss.position()) <= range
                        || trails.values().stream().anyMatch(t -> t.getLast().distanceTo(p) <= 3)) {
                    var glyph = new Glyph(p, now, now + lifetime());
                    active.put(p, glyph);
                    events.add(new Placed(glyph));
                }
            }
        }
        previous = placed;
        trails.keySet().retainAll(flying);
        var live = active.values().stream().sorted(Comparator.comparingDouble(g -> origin.distanceTo(g.center()))).toList();
        var paths = trails.values().stream().map(List::copyOf)
                .sorted(Comparator.comparingDouble(t -> origin.distanceTo(t.getLast()))).toList();
        String state = !live.isEmpty() ? "placed" : !paths.isEmpty() ? "thrown" : held ? "carried" : "none";
        return new Snapshot(state, live, paths, held, List.copyOf(events));
    }

    private void resolve(Set<Vec3> placed, long now, List<Event> events) {
        var it = active.values().iterator();
        while (it.hasNext()) {
            var glyph = it.next();
            boolean present = placed.contains(glyph.block());
            if (present && now < glyph.deadline() + 3000) continue;
            it.remove();
            Long broken = breaks.remove(glyph.block());
            if (!present && broken != null && broken >= glyph.seenAt() && Math.abs(now - broken) <= 1000) {
                events.add(new Cleared(glyph.left(broken)));
            } else if (!present && now >= glyph.deadline() - 750) {
                timing.observe(now - glyph.seenAt());
                events.add(new Missed());
            } else {
                events.add(new Gone());
            }
        }
    }
}
