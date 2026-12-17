package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.BlockSeen;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

final class PitWatch {
    static final Set<String> DEFAULT_PIT_BLOCKS = Set.of(); // Await a live capture.
    private final Set<Integer> thresholds = new TreeSet<>(Comparator.reverseOrder());
    private final Set<Integer> fired = new HashSet<>();
    private final Set<String> ids = new HashSet<>(DEFAULT_PIT_BLOCKS);
    private Set<Vec3> blocks = Set.of();
    private double previous = Double.NaN;
    private long maximum;
    private Instant missing;
    private Instant ignition;
    private boolean inside;
    long lead = 15;

    PitWatch(String percents, String blockIds) {
        for (String token : percents.split(",")) {
            try {
                int percent = Integer.parseInt(token.strip());
                if (percent > 0 && percent < 100) thresholds.add(percent);
            } catch (NumberFormatException ignored) {
                // Keep valid entries even if a neighbour is malformed.
            }
        }
        for (String token : blockIds.split(",")) {
            if (!token.isBlank()) ids.add(token.strip());
        }
    }

    Set<String> ids() { return Set.copyOf(ids); }

    List<Integer> onHealth(long health, long max, int tier, Instant now) {
        expire(now);
        if (max <= 0 || health < 0) {
            if (missing == null) missing = now;
            return List.of();
        }
        missing = null;
        if (maximum != max || tier < 3) reset();
        if (tier < 3) return List.of();
        maximum = max;
        double current = 100.0 * health / max;
        var crossed = new ArrayList<Integer>();
        for (int percent : thresholds) {
            if (current > percent + 5) fired.remove(percent);
            if (previous > percent && current <= percent && fired.add(percent)) crossed.add(percent);
        }
        previous = current;
        if (!crossed.isEmpty()) start(now);
        return crossed;
    }

    private void reset() {
        fired.clear();
        previous = Double.NaN;
        maximum = 0;
        ignition = null;
        inside = false;
        blocks = Set.of();
    }

    private void expire(Instant now) {
        if (missing != null && now.isAfter(missing.plusSeconds(5))) {
            reset();
            missing = null;
        }
        if (ignition != null && !now.isBefore(ignition.plusSeconds(6))) ignition = null;
    }

    private void start(Instant now) {
        ignition = now.plusMillis(lead * 100);
    }

    boolean onBlocks(List<BlockSeen> placed, Optional<Vec3> player, Instant now) {
        expire(now);
        var nearby = new LinkedHashSet<Vec3>();
        inside = false;
        if (player.isPresent() && !ids.isEmpty()) {
            Vec3 feet = player.get();
            for (var block : placed) {
                if (block.holder() != BlockSeen.Holder.PLACED || !ids.contains(block.block())) continue;
                Vec3 center = block.position().add(.5, .5, .5);
                if (feet.distanceTo(center) > 8) continue;
                nearby.add(block.position());
                if (Math.hypot(feet.x() - center.x(), feet.z() - center.z()) <= 1
                        && Math.abs(feet.y() - center.y()) <= 1.5) inside = true;
                if (nearby.size() == 32) break;
            }
        }
        boolean added = !blocks.containsAll(nearby);
        blocks = nearby;
        if (added) start(now);
        return added;
    }

    record State(boolean active, boolean burning, double seconds, boolean inPit, Set<Vec3> blocks) {}

    State state(Instant now) {
        expire(now);
        if (ignition == null) return new State(false, false, 0, false, Set.of());
        double left = Math.max(0, Math.round(Duration.between(now, ignition).toMillis() / 100.0) / 10.0);
        return new State(true, !now.isBefore(ignition), left, inside, Collections.unmodifiableSet(blocks));
    }
}
