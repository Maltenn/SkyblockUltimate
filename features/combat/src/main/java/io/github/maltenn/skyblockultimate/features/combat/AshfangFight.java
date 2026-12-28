package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.world.Mob;
import io.github.maltenn.skyblockultimate.features.combat.AshfangScan.Frame;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class AshfangFight {
    /** The earliest: SkyHanni counts 46.1 seconds, the wiki says 50. "Any moment" stays until both have passed. */
    static final long RECALL_MS = 46_100;
    private static final long RECALL_OPEN_MS = 5000;
    enum State { IDLE, ON, DONE, LOST }
    record Changes(boolean started, boolean delivered, boolean seenRecall, List<Double> warnings) {}

    static final class Stats {
        long kills, bestMs, totalMs, souls;
        /** Kills whose start we saw. Only these have a time. */
        long timed;

        long averageMs() { return timed == 0 ? 0 : totalMs / timed; }

        String encode() {
            return "v1," + kills + "," + bestMs + "," + totalMs + "," + souls + "," + timed;
        }

        static Stats decode(String label) {
            var stats = new Stats();
            String[] fields = label.split(",", -1);
            if (fields.length != 5 && fields.length != 6 || !fields[0].equals("v1")) return stats;
            try {
                stats.kills = Long.parseLong(fields[1]);
                stats.bestMs = Long.parseLong(fields[2]);
                stats.totalMs = Long.parseLong(fields[3]);
                stats.souls = Long.parseLong(fields[4]);
                stats.timed = fields.length == 6 ? Long.parseLong(fields[5]) : stats.kills;
                if (stats.kills < 0 || stats.bestMs < 0 || stats.totalMs < stats.bestMs || stats.souls < 0
                        || stats.timed < 0 || stats.timed > stats.kills)
                    return new Stats();
                return stats;
            } catch (NumberFormatException invalid) {
                return new Stats();
            }
        }
    }

    final Stats stats;
    final DamageRate rate = new DamageRate();
    private final Set<Integer> warned = new HashSet<>();
    private Frame previous = Frame.EMPTY;
    private long start, lastBoss, frozenUntil, recallAt = -1, killedAt = -1;
    private boolean pendingSoul, announced;
    /** False when the fight was already running when we came. */
    boolean timed;
    State state = State.IDLE;
    long delivered, deaths, health, maximum;
    String candidate;

    AshfangFight(Stats stats) { this.stats = stats; }

    boolean active() { return state == State.ON; }
    boolean recent(long now) { return state == State.DONE && now - killedAt < 8000; }
    long elapsed(long now) { return (state == State.DONE ? killedAt : now) - start; }
    long frozen(long now) { return Math.max(0, frozenUntil - now); }
    long recall(long now) {
        return recallAt < 0 || now >= recallAt + RECALL_OPEN_MS ? -1 : Math.max(0, recallAt - now);
    }

    private boolean begin(long now, boolean fromStart) {
        if (active() || (killedAt >= 0 && now - killedAt < 10_000)) return false;
        state = State.ON;
        timed = fromStart;
        start = lastBoss = now;
        delivered = deaths = health = maximum = 0;
        warned.clear();
        rate.reset();
        return true;
    }

    boolean freeze(long now) {
        return freeze(now, false);
    }

    boolean freeze(long now, boolean baseline) {
        boolean started = begin(now, !baseline);
        if (active()) frozenUntil = now + 3000;
        return started;
    }

    private void mark(long now) {
        recallAt = now + RECALL_MS;
        announced = false;
    }

    boolean due(long now) {
        if (announced || recall(now) != 0) return false;
        announced = true;
        return true;
    }

    void baseline() {
        previous = Frame.EMPTY;
        pendingSoul = false;
    }

    Changes read(Frame frame, long now, double warn, boolean baseline) {
        Mob boss = frame.boss();
        long hp = boss == null ? -1 : boss.health().orElse(-1);
        long max = boss == null ? -1 : boss.maxHealth().orElse(-1);
        boolean started = (!frame.blazes().isEmpty() || (hp >= 0 && hp < max))
                && begin(now, !baseline && (hp < 0 || hp >= max * .8));
        if (!active()) return new Changes(false, false, false, List.of());
        if (boss != null) lastBoss = now;
        if (frame.candidate() != null) candidate = frame.candidate();

        boolean seen = !baseline && boss != null && frame.blazes().isEmpty() && !previous.blazes().isEmpty()
                && previous.blazes().values().stream().allMatch(b -> b.mob().position().distanceTo(boss.position()) <= 4);
        // Only newly sighted bodies can start a wave. Persistent blazes must not slide the timer.
        if (seen || ((recallAt < 0 || now - (recallAt - RECALL_MS) >= 10_000)
                && frame.blazes().keySet().stream().anyMatch(id -> !previous.blazes().containsKey(id)))) mark(now);

        boolean vanished = !baseline && boss != null && previous.souls().entrySet().stream()
                .anyMatch(e -> !frame.souls().containsKey(e.getKey()) && e.getValue().distanceTo(boss.position()) <= 4);
        // A single 2M step can explain at most one disappearance.
        boolean hit = !baseline && (pendingSoul || vanished) && hp >= 0 && previous.boss() != null
                && previous.boss().id() == boss.id() && Math.abs(health - hp - 2_000_000) <= 500_000;
        pendingSoul = vanished && (!hit || pendingSoul);
        if (hit) {
            delivered++;
            stats.souls++;
        }
        if (hp >= 0) {
            health = hp;
            rate.sample(boss.id(), Instant.ofEpochMilli(now), hp);
        }
        if (max > 0) maximum = max;

        var warnings = new ArrayList<Double>();
        frame.orbs().forEach((id, point) -> {
            double distance = frame.player().distanceTo(point);
            var old = previous.orbs().get(id);
            if (!baseline && distance <= warn && old != null && old.distanceTo(previous.player()) > warn
                    && warned.add(id)) warnings.add(distance);
        });
        previous = frame;
        return new Changes(started && !baseline, hit, seen, warnings);
    }

    private void end(State result) {
        state = result;
        recallAt = -1;
        frozenUntil = 0;
        candidate = null;
        baseline();
    }

    void tick(long now) {
        if (active() && now - lastBoss >= 20_000) end(State.LOST);
        if (state == State.DONE && !recent(now)) state = State.IDLE;
    }

    boolean kill(long now) {
        if (!active() || (killedAt >= 0 && now - killedAt < 10_000)) return false;
        killedAt = now;
        end(State.DONE);
        long duration = elapsed(now);
        stats.kills++;
        if (timed) {
            stats.totalMs += duration;
            if (++stats.timed == 1 || duration < stats.bestMs) stats.bestMs = duration;
        }
        return true;
    }
}
