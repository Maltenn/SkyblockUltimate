package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.world.BlockChanged;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.*;

/** All deadlines use the same phase clock. Changing the duration shifts every deadline equally. */
final class TerracottaPhase {
    static final int TICKS_PER_SECOND = 20;
    static final int WARNING = 2 * TICKS_PER_SECOND;
    record Pot(Vec3 position, double started) {}

    private final List<Pot> pots = new ArrayList<>();
    private final Set<Vec3> warned = new HashSet<>();
    private String floor;
    private long duration, respawns;

    boolean begin(String boss, String candidate) {
        if (active() || !"Sadan".equals(boss) || !Set.of("", "F6", "M6").contains(candidate)) return false;
        floor = candidate;
        return true;
    }

    void configure(long normal, long master) {
        duration = "M6".equals(floor) ? master : normal;
    }

    boolean active() { return floor != null; }
    String floor() { return floor; }
    long respawns() { return respawns; }
    int waiting() { return pots.size(); }
    Pot pot(int index) { return pots.get(index); }
    double remaining(Pot pot, double now) { return pot.started + duration - now; }

    void change(BlockChanged event, double now) {
        if (!active()) return;
        boolean from = TerracottaPots.IDS.contains(event.from());
        if (from == TerracottaPots.IDS.contains(event.to())) return;
        Vec3 pos = event.position();
        if (from) {
            if (pots.removeIf(pot -> pot.position.equals(pos))) respawns++;
            warned.remove(pos);
        } else if (pots.stream().noneMatch(pot -> pot.position.equals(pos))) {
            // Clock corrections can put a later change before an earlier one.
            int index = pots.size();
            while (index > 0 && pots.get(index - 1).started > now) index--;
            pots.add(index, new Pot(pos, now));
        }
    }

    boolean expireNext(double now) {
        if (pots.isEmpty() || remaining(pots.getFirst(), now) > 0) return false;
        warned.remove(pots.removeFirst().position);
        respawns++;
        return true;
    }

    boolean warn(double now) {
        boolean sound = false;
        for (Pot pot : pots) {
            if (remaining(pot, now) > WARNING) break;
            sound |= warned.add(pot.position);
        }
        return sound;
    }

    void clearPots() {
        pots.clear();
        warned.clear();
    }

    void reset() {
        clearPots();
        floor = null;
        respawns = 0;
    }
}
