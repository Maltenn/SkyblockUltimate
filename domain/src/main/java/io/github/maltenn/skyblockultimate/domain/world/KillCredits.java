package io.github.maltenn.skyblockultimate.domain.world;

import io.github.maltenn.skyblockultimate.api.world.KillCredited;
import io.github.maltenn.skyblockultimate.api.world.MobDied;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Decides which deaths are the player's own. Time is counted in entity reads (one every 4 ticks), so a
 * replay decides as the game did. In the recording of 2026-12-17 Combat XP shows 1 to 10 ticks after
 * the read that saw the death, at times one read before it, and repeats while it stays on screen.
 */
final class KillCredits {
    /** About ten seconds. */
    static final int HIT_READS = 50;
    static final int XP_AFTER = 3;
    static final int XP_BEFORE = 1;
    static final double RANGE = 48;

    private record Waiting(MobDied death, int read) {}

    private final Consumer<KillCredited> credit;
    private final Map<Integer, Integer> hits = new HashMap<>();
    private final Deque<Waiting> waiting = new ArrayDeque<>();
    private int read;
    private int xpRead = Integer.MIN_VALUE;

    KillCredits(Consumer<KillCredited> credit) {
        this.credit = credit;
    }

    void nextRead() {
        read++;
        if (!hits.isEmpty()) hits.values().removeIf(at -> read - at > HIT_READS);
        while (!waiting.isEmpty() && read - waiting.getFirst().read > XP_AFTER) waiting.removeFirst();
    }

    void attacked(int id) {
        hits.put(id, read);
    }

    boolean hit(int id) {
        return hits.containsKey(id);
    }

    /** @param mobs ids of the bodies with a health tag: Goblins and other mobs with a player's shape take no credit */
    void died(MobDied death, Vec3 place, Facts.Entities seen, Set<Integer> mobs) {
        if (hits.remove(death.id()) != null) {
            credit.accept(new KillCredited(death, KillCredited.Proof.HIT));
        } else if (closest(place, seen, mobs)) {
            // Long arithmetic: xpRead starts at the smallest int.
            if ((long) read - xpRead <= XP_BEFORE) {
                credit.accept(new KillCredited(death, KillCredited.Proof.COMBAT_XP));
            } else {
                waiting.addLast(new Waiting(death, read));
            }
        }
    }

    /** The action bar shows a Combat XP gain right now, new or still on screen. */
    void combatXp() {
        xpRead = read;
        while (!waiting.isEmpty()) {
            credit.accept(new KillCredited(waiting.removeFirst().death, KillCredited.Proof.COMBAT_XP));
        }
    }

    void clear() {
        hits.clear();
        waiting.clear();
        xpRead = Integer.MIN_VALUE;
        read = 0;
    }

    private static boolean closest(Vec3 place, Facts.Entities seen, Set<Integer> mobs) {
        double mine = place.distanceTo(new Vec3(seen.x(), seen.y(), seen.z()));
        if (mine > RANGE) return false;
        for (var other : seen.entities()) {
            if (Facts.SeenEntity.PLAYER.equals(other.kind()) && !mobs.contains(other.id())
                    && place.distanceTo(new Vec3(other.x(), other.y(), other.z())) < mine) {
                return false;
            }
        }
        return true;
    }
}
