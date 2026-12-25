package io.github.maltenn.skyblockultimate.features.items;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Group successive slot updates and XP lines from one collection before attributing the gain. */
final class CollectWatch {
    record Sample(String id, String skill, long removed, double xp) {}

    /** Collect All empties every slot at once. Stacks taken by hand go one click at a time. */
    private static final long AT_ONCE = 150;

    private final XpRates rates;
    private final Map<String, Long> removed = new HashMap<>();
    private final Map<String, Double> gains = new HashMap<>();
    private MinionStorageReading previous;
    private long window;
    private long lastDecrease;
    private boolean byHand;

    CollectWatch(XpRates rates, long window) {
        this.rates = rates;
        this.window = window;
    }

    void window(long millis) {
        window = millis;
    }

    boolean sameMinion(MinionStorageReading next) {
        return previous != null && next != null && previous.name().equals(next.name())
                && previous.tier() == next.tier();
    }

    void onReading(MinionStorageReading next, long now) {
        onReading(next, now, Map.of(), true);
    }

    /**
     * @param chest what the chest beside the minion held, which Collect All takes as well
     * @param sure whether that is up to date
     * @return whether everything was collected
     */
    boolean onReading(MinionStorageReading next, long now, Map<String, Long> chest, boolean sure) {
        boolean all = sameMinion(next) && previous.storedTotal() > 0 && next.storedTotal() == 0;
        // The last stack taken by hand looks the same, but leaves the chest alone. Then nothing can be learned.
        byHand = all && (!removed.isEmpty() && now - lastDecrease > AT_ONCE
                || previous.stored().size() == 1 && previous.storedTotal() <= 64);
        if (!sameMinion(next)) {
            clear();
        } else {
            previous.stored().forEach((id, before) -> {
                long delta = before - next.stored().getOrDefault(id, 0L);
                if (delta > 0) {
                    removed.merge(id, delta, Long::sum);
                    lastDecrease = now;
                }
            });
        }
        if (all) {
            if (sure && (chest.isEmpty() || !byHand)) chest.forEach((id, count) -> removed.merge(id, count, Long::sum));
            else clear(); // The XP may be for items nobody counted.
        }
        previous = next;
        return all;
    }

    /** Whether the last reading may have been emptied stack by stack, which leaves the chest as it was. */
    boolean byHand() { return byHand; }

    void onXp(String skill, double gained, long now) {
        if (removed.isEmpty() || now < lastDecrease || now - lastDecrease > window
                || gained <= 0 || !Double.isFinite(gained)) return;
        if (MinionSkills.skillOf(previous.name()).orElse(skill).equals(skill)) {
            gains.merge(skill, gained, Double::sum);
        }
    }

    Optional<Sample> settle(long now) {
        if (removed.isEmpty() || now - lastDecrease <= window) return Optional.empty();
        var sample = gains.size() == 1 ? attribute(gains.entrySet().iterator().next()) : Optional.<Sample>empty();
        clear();
        return sample;
    }

    private Optional<Sample> attribute(Map.Entry<String, Double> gain) {
        String skill = gain.getKey();
        double xp = gain.getValue();
        String target = null;
        // What gives nothing in this skill leaves the gain to the rest.
        var giving = new HashMap<>(removed);
        giving.keySet().removeIf(id -> MinionXpTable.silent(id, skill));
        if (giving.isEmpty()) giving.putAll(removed);
        for (var entry : giving.entrySet()) {
            var rate = rates.rate(entry.getKey()).filter(r -> r.skill().equals(skill));
            if (giving.size() > 1 && rate.isPresent()) {
                xp -= entry.getValue() * rate.get().xpPerItem();
            } else {
                if (target != null) return Optional.empty();
                target = entry.getKey();
            }
        }
        if (target == null || xp <= 0 || !Double.isFinite(xp)) return Optional.empty();
        return Optional.of(new Sample(target, skill, removed.get(target), xp));
    }

    private void clear() {
        removed.clear();
        gains.clear();
    }
}
