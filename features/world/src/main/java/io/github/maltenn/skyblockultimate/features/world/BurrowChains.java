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
    /** @param arrow told by an arrow, not by a cast */
    record Step(int chain, int step, int length, List<Fit> blocks, long added, boolean arrow) {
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
    /** Where an arrow said a chain goes on, known by the time of its last dig. Kept after the chain ran out. */
    private record Target(long lastDig, List<Fit> blocks) {}
    private static final int MAX_TARGETS = 14, MAX_BLOCKS = 12;
    private final List<Target> targets = new ArrayList<>();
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

    private static final Runnable NOTHING = () -> {};
    private Runnable saved = NOTHING;

    /** Called when an arrow or a cast changed what {@link #encode} keeps. Close it with the feature, as above. */
    Subscription onTargets(Runnable listener) {
        saved = listener;
        return () -> {
            if (saved == listener) saved = NOTHING;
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
        // With all chains running, the spade is done with the ones that ran out before (SBO ExpiredChains.kt).
        if (active() == MAX_CHAINS) targets.removeIf(target -> now - target.lastDig >= EXPIRE);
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

    private Step next(List<Fit> blocks, long now, boolean arrow) {
        Step step = new Step(lastDig.id, lastDig.index + 1, lastDig.length, List.copyOf(blocks), now, arrow);
        steps.add(step);
        return step;
    }

    /** The chain this arrow belongs to, or 0. */
    int linkArrow(List<Fit> candidates, long now) {
        if (lastDig == null || now - lastDig.lastDig >= LINK || candidates.isEmpty()) return 0;
        if (arrow != null) steps.remove(arrow);
        arrow = next(candidates, now, true);
        long dig = lastDig.lastDig;
        targets.removeIf(target -> target.lastDig == dig);
        if (targets.size() == MAX_TARGETS) targets.removeFirst();
        targets.add(new Target(dig, List.copyOf(candidates.subList(0, Math.min(MAX_BLOCKS, candidates.size())))));
        saved.run();
        if (spade != null) {
            Fit b = spade.blocks.getFirst();
            if (arrow.distanceSquared(b.x(), b.y(), b.z()) <= MATCH * MATCH) {
                steps.remove(spade);
                spade = null;
            }
        }
        return lastDig.id;
    }

    /**
     * The spade points once more at a chain that ran out, where nothing is left to dig. True once per chain.
     * Source: SBO ExpiredChains.kt (Apache-2.0).
     */
    boolean ranOut(Fit block, long now) {
        expire(now);
        for (int i = targets.size() - 1; i >= 0; i--) {
            Target target = targets.get(i);
            if (!target.blocks.contains(block)) continue;
            if (now - target.lastDig < EXPIRE) return false;
            targets.remove(i);
            saved.run();
            return true;
        }
        return false;
    }

    /** The chain this cast belongs to, or 0. */
    int linkSpade(Fit b, long now) {
        boolean open = lastDig != null && now - lastDig.lastDig < EXPIRE;
        if (open && spade != null) steps.remove(spade);
        Step known = nearest(b.x(), b.y(), b.z(), 0, 0, MATCH * MATCH);
        if (open) spade = known == null ? next(List.of(b), now, false) : null;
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

    /** Burrows lie close together. Of the found ones that match a step, it belongs to the closest only, and to none while an arrow's own guess is closer (SBO ChainTracker.kt isChainEnd). */
    Step stepAt(Burrow b, List<Burrow> shown) {
        Step step = stepAt(b);
        if (step == null || b.kind() == BurrowKind.GUESS) return step;
        double distance = step.distanceSquared(b.x(), b.y(), b.z());
        for (int i = 0; i < shown.size(); i++) {
            Burrow other = shown.get(i);
            // A cast's guess is only near its burrow, so it takes nothing away from a found one.
            if (other.kind() != BurrowKind.START && (other.kind() != BurrowKind.GUESS || step.arrow)
                    && step.distanceSquared(other.x(), other.y(), other.z()) < distance && stepAt(other) == step) return null;
        }
        return step;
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

    /** @return where the mob was dug out that ended its chain, or null */
    Vec3 death(long now) {
        expire(now);
        Vec3 at = mobAt;
        mobAt = null;
        if (at == null || now - spawned >= 300_000) return null;
        for (Chain c : chains) {
            if (mobChain == 0 || mobChain == c.id) {
                remove(c);
                failed.accept(c, "death");
                break;
            }
        }
        return at;
    }

    long nextExpiry() { return chains.getFirst().lastDig + EXPIRE; }

    void expire(long now) {
        while (!chains.isEmpty() && now - chains.getFirst().lastDig >= EXPIRE) {
            Chain c = chains.getFirst();
            drop(c);
            failed.accept(c, "expired");
        }
    }

    private void remove(Chain c) {
        targets.removeIf(target -> target.lastDig == c.lastDig);
        drop(c);
    }

    private void drop(Chain c) {
        chains.remove(c);
        steps.removeIf(step -> step.chain == c.id);
        if (lastDig == c) {
            lastDig = null;
            spade = arrow = null;
        }
        if (mobChain == c.id) mobAt = null;
    }

    /** Open chains, and where they go on for {@link #ranOut}. Other predictions belong to a lobby. */
    String encode() {
        var text = new StringBuilder();
        for (Chain c : chains) text.append(text.isEmpty() ? "" : ",").append(c.index).append('/').append(c.length)
                .append('/').append(c.lastDig).append('/').append(c.firstDig);
        for (Target target : targets) {
            text.append(';').append(target.lastDig);
            for (Fit b : target.blocks) text.append('/').append(b.x()).append('/').append(b.y()).append('/').append(b.z());
        }
        return text.toString();
    }

    /** After a game restart: chains whose own half hour has not passed yet. */
    void restore(String text, long now) {
        clear();
        String[] saved = text.split(";");
        for (int i = 1; i < saved.length && targets.size() < MAX_TARGETS; i++) {
            String[] f = saved[i].split("/");
            try {
                var blocks = new ArrayList<Fit>();
                for (int at = 1; at + 2 < f.length; at += 3)
                    blocks.add(new Fit(Integer.parseInt(f[at]), Integer.parseInt(f[at + 1]), Integer.parseInt(f[at + 2])));
                targets.add(new Target(Long.parseLong(f[0]), List.copyOf(blocks)));
            } catch (NumberFormatException broken) {
                // One old arrow less.
            }
        }
        for (String part : saved[0].split(",")) {
            String[] f = part.split("/");
            try {
                if (f.length != 4 || chains.size() == MAX_CHAINS) continue;
                int index = Integer.parseInt(f[0]), length = Integer.parseInt(f[1]);
                long last = Long.parseLong(f[2]), first = Long.parseLong(f[3]);
                if (index >= 1 && index < length && first <= last && last <= now && now - last < EXPIRE)
                    chains.add(new Chain(++serial, index, length, last, first));
            } catch (NumberFormatException broken) {
                // The next dig writes a good one.
            }
        }
        chains.sort(java.util.Comparator.comparingLong(Chain::lastDig));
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
        targets.clear();
        serial = 0;
    }
}
