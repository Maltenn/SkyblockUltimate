package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.features.world.BurrowTracker.Burrow;
import io.github.maltenn.skyblockultimate.features.world.SpadeCurve.Fit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Session progress in last-dig order. Progress and predictions stay after a lobby change. */
final class BurrowChains {
    /** SBO ExpiredChains, maximum concurrent chains. */
    static final int MAX_CHAINS = 7;
    /** SBO ChainTracker and SkyHanni GriffinBurrowHelper, idle timeout in milliseconds. */
    static final long EXPIRE = 30 * 60_000L;
    /** SBO ChainTracker, prediction tolerance in blocks. */
    static final int MATCH = 10;
    /** SBO ChainTracker, arrow window in milliseconds. */
    static final long LINK = 5000;

    record Chain(int id, int index, int length, long lastDig, long firstDig) {}
    record Dig(boolean started, boolean finished, int chain, int active, long minutes) {}
    record Step(int chain, int step, int length, List<Fit> blocks, long added) {
        boolean end() { return step == length; }

        double distanceSquared(double x, double y, double z) {
            double best = Double.POSITIVE_INFINITY;
            for (int i = 0; i < blocks.size(); i++) {
                Fit b = blocks.get(i);
                double dx = b.x() - x, dy = b.y() - y, dz = b.z() - z;
                best = Math.min(best, dx * dx + dy * dy + dz * dz);
            }
            return best;
        }
    }

    private final List<Chain> chains = new ArrayList<>();
    private final List<Step> steps = new ArrayList<>();
    private static final BiConsumer<Chain, String> NOBODY = (chain, reason) -> {};
    private BiConsumer<Chain, String> failed = NOBODY;
    private int serial;
    private Chain lastDig;
    private Step spade, arrow;
    private Vec3 mobAt;
    private int mobChain;
    private long spawned;

    /** Close it with the feature: the chains outlive every session and must not hold one. */
    Subscription onFailure(BiConsumer<Chain, String> listener) {
        failed = listener;
        return () -> {
            if (failed == listener) failed = NOBODY;
        };
    }

    int active() { return chains.size(); }
    /** The chain of the last dig, 0 when none is open. */
    int current() { return lastDig == null ? 0 : lastDig.id; }

    boolean running(int id) {
        for (int i = 0; i < chains.size(); i++) if (chains.get(i).id == id) return true;
        return false;
    }

    void resolveMob(Vec3 at) {
        if (mobAt != null && mobAt.distanceTo(at) <= 4) mobAt = null;
    }

    Dig dug(int index, int length, Vec3 at, long now) {
        expire(now);
        resolveMob(at);
        Chain previous = index == 1 ? null : match(index, length, at);
        boolean finished = index == length;
        if (previous != null) remove(previous);
        else if (!finished && active() == MAX_CHAINS) remove(chains.getFirst());
        int id = previous == null ? ++serial : previous.id;
        long first = previous == null ? now : previous.firstDig;
        spade = arrow = null;
        lastDig = finished ? null : new Chain(id, index, length, now, first);
        if (!finished) chains.add(lastDig);
        return new Dig(previous == null, finished, id, active(), (now - first) / 60_000);
    }

    private Chain match(int index, int length, Vec3 at) {
        Step predicted = nearest(at.x(), at.y(), at.z(), index, length, Double.POSITIVE_INFINITY);
        for (Chain c : chains) {
            if (predicted != null ? c.id == predicted.chain : c.index == index - 1 && c.length == length)
                return c;
        }
        return null;
    }

    private Step next(List<Fit> blocks, long now) {
        Step step = new Step(lastDig.id, lastDig.index + 1, lastDig.length, List.copyOf(blocks), now);
        steps.add(step);
        return step;
    }

    /** The chain this arrow belongs to, or 0. */
    int linkArrow(List<Fit> candidates, long now) {
        if (lastDig == null || now - lastDig.lastDig >= LINK || candidates.isEmpty()) return 0;
        if (arrow != null) steps.remove(arrow);
        arrow = next(candidates, now);
        if (spade != null) {
            Fit b = spade.blocks.getFirst();
            if (arrow.distanceSquared(b.x(), b.y(), b.z()) <= MATCH * MATCH) {
                steps.remove(spade);
                spade = null;
            }
        }
        return lastDig.id;
    }

    /** The chain this cast belongs to, or 0. */
    int linkSpade(Fit b, long now) {
        boolean open = lastDig != null && now - lastDig.lastDig < EXPIRE;
        if (open && spade != null) steps.remove(spade);
        Step known = nearest(b.x(), b.y(), b.z(), 0, 0, MATCH * MATCH);
        if (open) spade = known == null ? next(List.of(b), now) : null;
        if (known != null) return known.chain;
        return open ? lastDig.id : 0;
    }

    private Step nearest(double x, double y, double z, int index, int length, double limit) {
        Step best = null;
        for (int i = 0; i < steps.size(); i++) {
            Step s = steps.get(i);
            if (index != 0 && (s.step != index || s.length != length)) continue;
            double distance = s.distanceSquared(x, y, z);
            if (distance <= limit) {
                best = s;
                limit = distance;
            }
        }
        return best;
    }

    Step stepAt(Vec3 point, BurrowKind kind) {
        return kind == BurrowKind.START ? null : nearest(point.x(), point.y(), point.z(), 0, 0, MATCH * MATCH);
    }

    Step stepAt(Burrow b) {
        return b.kind() == BurrowKind.START ? null : nearest(b.x(), b.y(), b.z(), 0, 0, MATCH * MATCH);
    }

    void prune(List<Burrow> shown, long now) {
        expire(now);
        for (int i = steps.size() - 1; i >= 0; i--) {
            Step step = steps.get(i);
            if (now - step.added >= EXPIRE || !visible(step, shown)) {
                steps.remove(i);
                if (step == arrow) arrow = null;
                if (step == spade) spade = null;
            }
        }
    }

    private static boolean visible(Step step, List<Burrow> shown) {
        for (int i = 0; i < shown.size(); i++) {
            Burrow b = shown.get(i);
            if (b.kind() != BurrowKind.START && step.distanceSquared(b.x(), b.y(), b.z()) <= MATCH * MATCH)
                return true;
        }
        return false;
    }

    void mob(Vec3 feet, long now) {
        Step step = stepAt(feet, BurrowKind.MOB);
        mobAt = feet;
        spawned = now;
        mobChain = step == null ? 0 : step.chain;
    }

    void death(long now) {
        expire(now);
        if (mobAt == null) return;
        mobAt = null;
        if (now - spawned >= 300_000) return;
        for (Chain c : chains) {
            if (mobChain == 0 || mobChain == c.id) {
                remove(c);
                failed.accept(c, "death");
                return;
            }
        }
    }

    long nextExpiry() { return chains.getFirst().lastDig + EXPIRE; }

    void expire(long now) {
        while (!chains.isEmpty() && now - chains.getFirst().lastDig >= EXPIRE) {
            Chain c = chains.getFirst();
            remove(c);
            failed.accept(c, "expired");
        }
    }

    private void remove(Chain c) {
        chains.remove(c);
        steps.removeIf(step -> step.chain == c.id);
        if (lastDig == c) {
            lastDig = null;
            spade = arrow = null;
        }
        if (mobChain == c.id) mobAt = null;
    }

    void forgetLobby() {
        lastDig = null;
        spade = arrow = null;
        mobAt = null;
    }

    void clear() {
        forgetLobby();
        steps.clear();
        chains.clear();
        serial = 0;
    }
}
