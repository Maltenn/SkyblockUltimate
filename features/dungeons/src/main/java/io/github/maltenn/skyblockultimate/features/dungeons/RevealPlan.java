package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.item.Rarity;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Absolute deadlines so skipped frames never stretch a reveal. */
final class RevealPlan {
    enum Phase { COVER, FLASH, REAL }
    record Loot(int slot, String name, double value, Rarity rarity) {}
    private static final long FLASH_MS = 90;
    record Turn(long at) {
        Phase phase(long now) {
            if (now < at) return Phase.COVER;
            return now < at + FLASH_MS ? Phase.FLASH : Phase.REAL;
        }
    }

    private final Map<Integer, Turn> turns = new HashMap<>();
    private final Loot best;
    private final long end;

    RevealPlan(List<Loot> loot, long start, long length, boolean slotOrder) {
        Comparator<Loot> slot = Comparator.comparingInt(Loot::slot);
        // Unpriced drops precede quotes. Only unpriced ties use rarity.
        var byValue = Comparator.comparingDouble(Loot::value)
                .thenComparing(item -> item.value() < 0 ? item.rarity() : Rarity.COMMON)
                .thenComparing(slot);
        var order = loot.stream().sorted(slotOrder ? slot : byValue).toList();
        best = order.getLast();
        int last = order.size() - 1;
        long first = start + 300;
        long span = length - 300 - FLASH_MS;
        long pause = Math.min(500, span * 3 / 5);
        for (int i = 0; i <= last; i++) {
            long delay = i == 0 ? 0 : i == last ? span : (span - pause) * i / (last - 1);
            turns.put(order.get(i).slot(), new Turn(first + delay));
        }
        end = turn(best.slot()).at() + FLASH_MS;
    }

    Loot best() { return best; }

    Turn turn(int slot) { return turns.get(slot); }

    Phase phase(int slot, long now) {
        Turn turn = turn(slot);
        return turn == null ? Phase.REAL : turn.phase(now);
    }

    boolean finished(long now) { return now >= end; }
}
