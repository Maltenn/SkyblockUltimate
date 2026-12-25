package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.AbilityCooldowns.Entry;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

final class CooldownBook {
    enum Source { MANA, CLICK, SERVER }

    private record Cycle(Entry entry, long loreMillis, Source source, String key) {}
    private final Map<String, Cycle> timers = new LinkedHashMap<>();
    private final Map<String, Long> learned = new LinkedHashMap<>();
    private boolean dungeon;
    /** Percent off as Mage, 0 for everyone else. */
    private long reduction;

    void dungeon(boolean inside) {
        dungeon = inside;
    }

    /** What a Mage takes off now. What was learned with it is kept apart. */
    void mage(long percent) {
        reduction = Math.clamp(percent, 0, 75);
    }

    private String key(String ability) {
        if (dungeon && reduction > 0) return "mage/" + ability;
        return dungeon ? "dungeon/" + ability : ability;
    }

    Entry current(String ability) {
        Cycle cycle = timers.get(ability);
        return cycle == null ? null : cycle.entry;
    }

    boolean cooling(String ability, long now) {
        Entry entry = current(ability);
        return entry != null && entry.readyMillis() > now;
    }

    Entry start(String ability, String itemId, double seconds, long now, Source source) {
        return start(ability, itemId, seconds, now, source, true);
    }

    /** @param reduced whether a Mage waits less for it */
    Entry start(String ability, String itemId, double seconds, long now, Source source, boolean reduced) {
        Cycle prior = timers.get(ability);
        String key = key(ability);
        if (prior != null && cooling(ability, now)) {
            if (source == Source.CLICK || now <= prior.entry.startedMillis()
                    || prior.entry.readyMillis() - now > 500) return null;
            // Only an early confirmation proves a reduction. A late reuse may just be player delay.
            if (source == Source.MANA && prior.source == Source.MANA && key.equals(prior.key)) {
                learn(prior, now - prior.entry.startedMillis());
            }
        }
        long lore = Math.round(seconds * 1000 * (dungeon && reduced ? 100 - reduction : 100) / 100);
        long duration = learned.getOrDefault(key, lore);
        if (duration <= 0) return null;
        Entry entry = new Entry(ability, itemId, now, now + duration);
        timers.put(ability, new Cycle(entry, lore, source, key));
        return entry;
    }

    /** The server just reported a use, so a new cycle starts even if ours still runs. Teaches nothing. */
    Entry confirm(String ability, String itemId, double seconds, long now) {
        Entry entry = new Entry(ability, itemId, now, now + Math.round(seconds * 1000));
        timers.put(ability, new Cycle(entry, 0, Source.SERVER, key(ability)));
        return entry;
    }

    Entry correct(String ability, double secondsLeft, long now) {
        return correct(ability, "", secondsLeft, now);
    }

    Entry correct(String ability, String itemId, double secondsLeft, long now) {
        long ready = now + Math.round(secondsLeft * 1000);
        Cycle cycle = timers.get(ability);
        if (cycle == null || !cooling(ability, now)) {
            Entry missed = new Entry(ability, itemId, now, ready);
            timers.put(ability, new Cycle(missed, 0, Source.SERVER, key(ability)));
            return missed;
        }
        Entry old = cycle.entry;
        Entry updated = new Entry(ability, old.itemId(), old.startedMillis(), ready);
        learn(cycle, ready - old.startedMillis());
        timers.put(ability, new Cycle(updated, cycle.loreMillis, cycle.source, cycle.key));
        return updated;
    }

    private void learn(Cycle cycle, long duration) {
        if (cycle.loreMillis <= 0 || duration <= 0 || !cycle.key.equals(key(cycle.entry.ability()))) return;
        if (Math.abs(duration - cycle.loreMillis) > cycle.loreMillis / 10) learned.put(cycle.key, duration);
        else learned.remove(cycle.key);
    }

    List<Entry> expire(long now) {
        var ready = timers.values().stream().map(Cycle::entry).filter(e -> e.readyMillis() <= now).toList();
        ready.forEach(e -> timers.remove(e.ability()));
        return ready;
    }

    List<Entry> active(long now) {
        return timers.values().stream().map(Cycle::entry).filter(e -> e.readyMillis() > now)
                .sorted(Comparator.comparingLong(Entry::readyMillis)).toList();
    }

    void forget() {
        timers.clear();
        learned.clear();
    }

    String encode() {
        StringJoiner out = new StringJoiner(";");
        learned.forEach((name, millis) -> {
            if (!name.contains(";") && !name.contains("=")) out.add(name + "=" + millis / 1000.0);
        });
        return out.toString();
    }

    void load(String text) {
        for (String pair : text.split(";")) {
            int split = pair.indexOf('=');
            if (split < 1) continue;
            try {
                double seconds = Double.parseDouble(pair.substring(split + 1));
                if (seconds >= 0.001 && seconds < 100_000_000) {
                    learned.put(pair.substring(0, split), Math.round(seconds * 1000));
                }
            } catch (NumberFormatException ignored) {
                // Ignore a damaged entry without losing the rest.
            }
        }
    }
}
