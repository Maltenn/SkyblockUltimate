package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayDeque;
import java.util.Optional;

/** One sighting, with a short window for late chat after a lost tag. */
final class TreeRun {
    enum State { ACTIVE, LOST, FELLED }
    record Estimate(double speed, long secondsLeft) {}
    private record Sample(long time, int percent) {}

    private final ArrayDeque<Sample> history = new ArrayDeque<>();
    private final long started;
    final int firstPercent;
    private TreeScan.Seen last;
    private State state = State.ACTIVE;
    private boolean warned;
    /** The tree ever named the player, or a number of cutters. */
    private boolean own;
    private long changed;

    TreeRun(TreeScan.Seen first, long now) {
        started = now;
        firstPercent = first.percent();
        read(first, now);
    }

    void read(TreeScan.Seen seen, long now) {
        if (last == null || last.percent() != seen.percent()) changed = now;
        if (last != null && last.percent() > seen.percent()) history.clear();
        last = seen;
        own |= seen.own();
        history.addLast(new Sample(now, seen.percent()));
        while (history.getFirst().time() < now - 10_000) history.removeFirst();
    }

    TreeScan.Seen last() { return last; }
    long seconds(long now) { return Math.max(0, now - started) / 1000; }
    boolean recent(long now) { return now - changed < 5000; }
    boolean active() { return state == State.ACTIVE; }
    boolean expired(long now) { return !active() && now - history.getLast().time() > 5000; }

    Optional<Estimate> estimate() {
        Sample first = history.getFirst();
        Sample end = history.getLast();
        long elapsed = end.time() - first.time();
        int rise = end.percent() - first.percent();
        if (elapsed < 1000 || rise <= 0 || end.time() - changed >= 1000) return Optional.empty();
        double speed = rise * 1000.0 / elapsed;
        return Optional.of(new Estimate(speed, (long) Math.ceil((100 - end.percent()) / speed)));
    }

    boolean almost(long threshold) {
        if (warned || last.percent() < threshold) return false;
        warned = true;
        return true;
    }

    boolean gone(Vec3 player) {
        if (!active()) return false;
        // Another player's tree that falls is not a felled one. Chat still confirms the player's own.
        state = own && last.percent() >= 90 && player.distanceTo(last.position()) <= 12 ? State.FELLED : State.LOST;
        return state == State.FELLED;
    }

    boolean chat(long now) {
        if (state == State.FELLED || expired(now)) return false;
        state = State.FELLED;
        return true;
    }
}
